package rs.sep.bank.payment;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rs.sep.bank.fx.ExchangeRateService;
import rs.sep.bank.ledger.Account;
import rs.sep.bank.ledger.AccountRepository;
import rs.sep.bank.qr.IpsQrCode;
import rs.sep.bank.qr.IpsQrFormat;
import rs.sep.bank.qr.Mod97;
import rs.sep.bank.qr.QrImageRenderer;
import rs.sep.bank.web.BankApiException;

/**
 * Spec. "2. Plaćanje QR kodom", korak 4: the customer scans the IPS QR code with the bank's mobile app and pays
 * from the logged-in user's account. Korak 5–6 (reserve funds, notify the PSP) are the same as for cards.
 */
@Service
public class QrPaymentService {

    private static final EnumSet<PaymentRequestStatus> FINAL = EnumSet.of(
            PaymentRequestStatus.SUCCEEDED, PaymentRequestStatus.FAILED, PaymentRequestStatus.EXPIRED);

    private final PaymentRequestRepository paymentRequests;
    private final AccountRepository accounts;
    private final PspNotifier notifier;

    QrPaymentService(PaymentRequestRepository paymentRequests, AccountRepository accounts, PspNotifier notifier) {
        this.paymentRequests = paymentRequests;
        this.accounts = accounts;
        this.notifier = notifier;
    }

    // ---- QR page shown in the customer's browser ----

    @Transactional(readOnly = true)
    QrPageView page(String paymentId) {
        var request = findQr(paymentId);
        if (request == null) {
            return QrPageView.closed("Sesija plaćanja nije pronađena.");
        }
        var status = request.effectiveStatus(Instant.now());
        if (status != PaymentRequestStatus.PENDING) {
            return QrPageView.closed("Sesija plaćanja nije više aktivna (status: " + status + ").");
        }
        var payee = request.getPayeeAccount();
        boolean converted = !ExchangeRateService.DOMESTIC_CURRENCY.equals(request.getCurrency());
        return new QrPageView(false, null, request.getAmount(), request.getCurrency(), request.getSettlementAmount(),
                converted ? request.getExchangeRate() : null, payee.getOwnerName(),
                Mod97.format(payee.getAccountNumber()), request.getQrReference(), request.getQrPayload(),
                request.getExpiresAt());
    }

    @Transactional(readOnly = true)
    byte[] image(String paymentId) {
        var request = findQr(paymentId);
        if (request == null || request.effectiveStatus(Instant.now()) != PaymentRequestStatus.PENDING) {
            return null;
        }
        return QrImageRenderer.png(request.getQrPayload(), 360);
    }

    /** Polled by the QR page; once final, the browser is sent back to the PSP like after a card payment. */
    @Transactional(readOnly = true)
    QrStatusView status(String paymentId) {
        var request = findQr(paymentId);
        if (request == null) {
            throw new BankApiException(HttpStatus.NOT_FOUND, "payment_not_found", "Payment was not found.");
        }
        var status = request.effectiveStatus(Instant.now());
        return new QrStatusView(status.name(), FINAL.contains(status) ? notifier.returnUrl(paymentId) : null);
    }

    // ---- Mobile banking app ----

    /** Validates a scanned code and tells the app what would be paid, before the user confirms. */
    @Transactional(readOnly = true)
    public QrPreview preview(UUID payerAccountId, String payload) {
        var validation = IpsQrFormat.validate(payload);
        if (!validation.valid()) {
            return QrPreview.invalid(validation.errors());
        }
        var code = validation.code();
        var payer = accounts.findById(payerAccountId).orElseThrow();
        var request = code.reference() == null ? null : paymentRequests.findByQrReference(code.reference()).orElse(null);
        String blocker = payabilityProblem(request, payload, payer, code);
        return new QrPreview(true, List.of(), code.payeeAccount(), Mod97.format(code.payeeAccount()), code.payeeName(),
                code.amount(), IpsQrFormat.CURRENCY, code.purpose(), code.reference(), code.paymentCode(),
                blocker == null, blocker);
    }

    /**
     * Pays a scanned IPS QR code from {@code payerAccountId}. The payment request row and both accounts are
     * locked, so a double tap, two phones scanning the same code, or two payments from the same account at once
     * can never charge twice or overdraw the account (spec. specijalni slučajevi 4 i 8).
     */
    @Transactional
    public QrPaymentResult pay(UUID payerAccountId, String payload) {
        var validation = IpsQrFormat.validate(payload);
        if (!validation.valid()) {
            throw new BankApiException(HttpStatus.BAD_REQUEST, "invalid_qr", String.join(" ", validation.errors()));
        }
        var code = validation.code();
        if (code.reference() == null) {
            throw notPayable();
        }
        var request = paymentRequests.lockByQrReference(code.reference()).orElseThrow(QrPaymentService::notPayable);
        if (!request.getQrPayload().equals(payload.strip())) {
            // The scanned code was altered (amount, account, ...) compared to the one the bank issued.
            throw new BankApiException(HttpStatus.CONFLICT, "qr_mismatch",
                    "Podaci iz QR koda ne odgovaraju nalogu za plaćanje.");
        }
        if (request.getStatus() != PaymentRequestStatus.PENDING || request.isAttemptUsed()) {
            throw new BankApiException(HttpStatus.CONFLICT, "qr_already_processed", "Ovaj nalog je već obrađen.");
        }
        if (request.isExpired(Instant.now())) {
            throw new BankApiException(HttpStatus.CONFLICT, "qr_expired", "Ovaj QR kôd je istekao.");
        }

        var payee = request.getPayeeAccount();
        if (payee.getId().equals(payerAccountId)) {
            throw new BankApiException(HttpStatus.CONFLICT, "same_account", "Platilac i primalac su isti račun.");
        }
        // Lock both accounts in a fixed order to avoid deadlocks between concurrent transfers.
        Account payer;
        Account lockedPayee;
        if (payerAccountId.compareTo(payee.getId()) < 0) {
            payer = lockAccount(payerAccountId);
            lockedPayee = lockAccount(payee.getId());
        } else {
            lockedPayee = lockAccount(payee.getId());
            payer = lockAccount(payerAccountId);
        }
        if (!request.tryConsumeAttempt()) {
            throw new BankApiException(HttpStatus.CONFLICT, "qr_already_processed", "Ovaj nalog je već obrađen.");
        }

        BigDecimal amount = request.getSettlementAmount();
        UUID globalTransactionId = UUID.randomUUID();
        Instant acquirerTimestamp = Instant.now();
        if (payer.reserve(amount, IpsQrFormat.CURRENCY)) {
            lockedPayee.credit(amount, IpsQrFormat.CURRENCY);
            request.succeedQr(payer, globalTransactionId, acquirerTimestamp);
        } else {
            request.failQr(payer, globalTransactionId, acquirerTimestamp);
        }
        notifier.notifyPspAfterCommit(request);
        return new QrPaymentResult(request.getStatus().name(), amount, IpsQrFormat.CURRENCY, payee.getOwnerName(),
                Mod97.format(payee.getAccountNumber()), request.getQrReference(), globalTransactionId,
                acquirerTimestamp, payer.getBalance());
    }

    @Transactional(readOnly = true)
    public List<QrHistoryItem> history(UUID payerAccountId) {
        return paymentRequests.findTop20ByPayerAccount_IdOrderByUpdatedAtDesc(payerAccountId).stream()
                .map(request -> new QrHistoryItem(request.getQrReference(), request.getPayeeAccount().getOwnerName(),
                        request.getSettlementAmount(), IpsQrFormat.CURRENCY, request.getStatus().name(),
                        request.getAcquirerTimestamp()))
                .toList();
    }

    private String payabilityProblem(PaymentRequest request, String payload, Account payer, IpsQrCode code) {
        if (request == null) {
            return "QR kôd je ispravan, ali ne odgovara nijednom aktivnom nalogu za plaćanje u ovoj banci.";
        }
        if (!request.getQrPayload().equals(payload.strip())) {
            return "Podaci iz QR koda ne odgovaraju nalogu za plaćanje.";
        }
        if (request.getStatus() != PaymentRequestStatus.PENDING || request.isAttemptUsed()) {
            return "Ovaj nalog je već obrađen.";
        }
        if (request.isExpired(Instant.now())) {
            return "Ovaj QR kôd je istekao.";
        }
        if (request.getPayeeAccount().getId().equals(payer.getId())) {
            return "Platilac i primalac su isti račun.";
        }
        if (!payer.hasFunds(code.amount(), IpsQrFormat.CURRENCY)) {
            return "Nemate dovoljno sredstava na računu.";
        }
        return null;
    }

    private PaymentRequest findQr(String paymentId) {
        return paymentRequests.findByPaymentId(paymentId)
                .filter(candidate -> candidate.getChannel() == PaymentChannel.QR).orElse(null);
    }

    private Account lockAccount(UUID id) {
        return accounts.lockById(id).orElseThrow(() ->
                new BankApiException(HttpStatus.NOT_FOUND, "account_not_found", "Account was not found."));
    }

    private static BankApiException notPayable() {
        return new BankApiException(HttpStatus.NOT_FOUND, "qr_payment_not_found",
                "QR kôd ne odgovara nijednom aktivnom nalogu za plaćanje u ovoj banci.");
    }

    record QrPageView(boolean closed, String closedReason, BigDecimal amount, String currency,
                      BigDecimal settlementAmount, BigDecimal exchangeRate, String payeeName, String payeeAccount,
                      String reference, String payload, Instant expiresAt) {

        static QrPageView closed(String reason) {
            return new QrPageView(true, reason, null, null, null, null, null, null, null, null, null);
        }
    }

    record QrStatusView(String status, String returnUrl) {
    }

    public record QrPreview(boolean valid, List<String> errors, String payeeAccount, String payeeAccountFormatted,
                            String payeeName, BigDecimal amount, String currency, String purpose, String reference,
                            String paymentCode, boolean payable, String reason) {

        static QrPreview invalid(List<String> errors) {
            return new QrPreview(false, errors, null, null, null, null, null, null, null, null, false,
                    "QR kôd nije ispravan NBS IPS QR kôd.");
        }
    }

    public record QrPaymentResult(String status, BigDecimal amount, String currency, String payeeName,
                                  String payeeAccount, String reference, UUID transactionId, Instant timestamp,
                                  BigDecimal balanceAfter) {
    }

    public record QrHistoryItem(String reference, String payeeName, BigDecimal amount, String currency, String status,
                                Instant timestamp) {
    }
}
