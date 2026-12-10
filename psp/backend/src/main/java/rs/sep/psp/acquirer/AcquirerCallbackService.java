package rs.sep.psp.acquirer;

import java.net.URI;
import java.util.EnumSet;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rs.sep.psp.audit.AuditEventType;
import rs.sep.psp.audit.AuditOutcome;
import rs.sep.psp.audit.PortalAuditService;
import rs.sep.psp.payment.PaymentTransaction;
import rs.sep.psp.payment.PaymentTransactionRepository;
import rs.sep.psp.payment.PaymentTransactionStatus;
import rs.sep.psp.web.PortalApiException;

/** Spec. korak 6: banka prosleđuje status, STAN, GLOBAL_TRANSACTION_ID i ACQUIRER_TIMESTAMP PSP-u. */
@Service
class AcquirerCallbackService {

    private static final Set<PaymentTransactionStatus> TERMINAL_STATUSES = EnumSet.of(
            PaymentTransactionStatus.SUCCEEDED, PaymentTransactionStatus.FAILED,
            PaymentTransactionStatus.CANCELED, PaymentTransactionStatus.ERROR);

    private final PaymentTransactionRepository transactions;
    private final MerchantNotifier notifier;
    private final PortalAuditService audit;
    private final String hmacSecret;

    AcquirerCallbackService(PaymentTransactionRepository transactions, MerchantNotifier notifier, PortalAuditService audit,
                            @Value("${psp.acquirer.hmac-secret}") String hmacSecret) {
        this.transactions = transactions;
        this.notifier = notifier;
        this.audit = audit;
        this.hmacSecret = hmacSecret;
    }

    @Transactional
    void handleNotification(String signature, AcquirerNotification notification) {
        if (notification.stan() == null || notification.paymentId() == null || notification.status() == null
                || notification.globalTransactionId() == null || notification.acquirerTimestamp() == null) {
            throw new PortalApiException(HttpStatus.BAD_REQUEST, "invalid_request", "Notification fields are missing.");
        }
        PaymentTransactionStatus status = parseStatus(notification.status());
        String canonical = notification.stan() + '|' + notification.paymentId() + '|' + notification.status() + '|'
                + notification.globalTransactionId() + '|' + notification.acquirerTimestamp();
        if (!HmacSigner.matches(hmacSecret, canonical, signature)) {
            throw new PortalApiException(HttpStatus.UNAUTHORIZED, "invalid_signature", "Signature is invalid.");
        }

        // Locked: the bank's notification and the status poller may report the same outcome concurrently.
        var transaction = transactions.lockByStan(notification.stan())
                .filter(candidate -> notification.paymentId().equals(candidate.getPaymentId()))
                .orElseThrow(() -> new PortalApiException(HttpStatus.NOT_FOUND, "transaction_not_found",
                        "Transaction was not found."));
        if (transaction.getStatus() != PaymentTransactionStatus.PENDING) {
            // Already finalized: a signed replay cannot overwrite a previously recorded status.
            return;
        }

        transaction.complete(status, notification.globalTransactionId(), notification.acquirerTimestamp());
        finalized(transaction);
    }

    /**
     * Applies a status the PSP itself fetched from the bank (spec. "PSP mora imati mehanizam kojim proverava
     * konačan status QR transakcije i obaveštava parking sistem"). Returns true if the transaction was finalized.
     */
    @Transactional
    boolean reconcile(AcquirerPaymentStatus bankStatus) {
        var transaction = transactions.lockByStan(bankStatus.stan())
                .filter(candidate -> bankStatus.paymentId() != null && bankStatus.paymentId().equals(candidate.getPaymentId()))
                .orElse(null);
        if (transaction == null || transaction.getStatus() != PaymentTransactionStatus.PENDING) {
            return false;
        }
        switch (bankStatus.status()) {
            case "SUCCEEDED", "FAILED" -> {
                if (bankStatus.globalTransactionId() == null || bankStatus.acquirerTimestamp() == null) {
                    return false;
                }
                transaction.complete(PaymentTransactionStatus.valueOf(bankStatus.status()),
                        bankStatus.globalTransactionId(), bankStatus.acquirerTimestamp());
            }
            case "EXPIRED" -> transaction.expire();
            default -> {
                return false;
            }
        }
        finalized(transaction);
        return true;
    }

    @Transactional(readOnly = true)
    URI resolveReturnUrl(String paymentId) {
        var transaction = transactions.findByPaymentId(paymentId).orElseThrow(() ->
                new PortalApiException(HttpStatus.NOT_FOUND, "transaction_not_found", "Transaction was not found."));
        return notifier.redirectTarget(transaction);
    }

    private void finalized(PaymentTransaction transaction) {
        audit.record(AuditEventType.PAYMENT_TRANSACTION_UPDATE, AuditOutcome.SUCCESS, null,
                transaction.getMerchant().getId(), transaction.getId());
        notifier.notifyMerchant(transaction);
    }

    private static PaymentTransactionStatus parseStatus(String value) {
        try {
            var status = PaymentTransactionStatus.valueOf(value);
            if (!TERMINAL_STATUSES.contains(status)) {
                throw new IllegalArgumentException();
            }
            return status;
        } catch (IllegalArgumentException exception) {
            throw new PortalApiException(HttpStatus.BAD_REQUEST, "invalid_request", "Status is not a final outcome.");
        }
    }
}
