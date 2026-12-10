package rs.sep.bank.payment;

import java.time.Instant;
import java.time.YearMonth;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rs.sep.bank.ledger.CardRepository;
import rs.sep.bank.ledger.CardValidation;
import rs.sep.bank.ledger.Hashes;

/** Spec. "1. Plaćanje platnom karticom", korak 4–6: the Acquirer bank's own card-entry page. */
@Service
class PaymentFormService {

    private final PaymentRequestRepository paymentRequests;
    private final CardRepository cards;
    private final PspNotifier notifier;

    PaymentFormService(PaymentRequestRepository paymentRequests, CardRepository cards, PspNotifier notifier) {
        this.paymentRequests = paymentRequests;
        this.cards = cards;
        this.notifier = notifier;
    }

    @Transactional(readOnly = true)
    FormView view(String paymentId) {
        var paymentRequest = paymentRequests.findByPaymentId(paymentId).orElse(null);
        if (isUsable(paymentRequest)) {
            return new FormView(paymentRequest.getAmount(), paymentRequest.getCurrency(), false, null);
        }
        return new FormView(null, null, true, "Sesija plaćanja nije pronađena ili nije više aktivna.");
    }

    @Transactional
    SubmissionResult submit(String paymentId, CardPaymentForm form) {
        var paymentRequest = paymentRequests.lockByPaymentId(paymentId)
                .filter(candidate -> candidate.getChannel() == PaymentChannel.CARD).orElse(null);
        if (paymentRequest == null) {
            return new SubmissionResult(Outcome.CLOSED, null, null);
        }
        if (paymentRequest.getStatus() != PaymentRequestStatus.PENDING) {
            // Already finalized (e.g. a resubmission): send the browser back without a second attempt.
            return new SubmissionResult(Outcome.REDIRECT, null, notifier.returnUrl(paymentId));
        }
        if (paymentRequest.isExpired(Instant.now())) {
            paymentRequest.expire();
            return new SubmissionResult(Outcome.CLOSED, null, null);
        }

        var brand = CardValidation.validatePan(form.getPan());
        if (brand.isEmpty()) {
            return formError("Broj kartice nije ispravan.");
        }
        var expiry = CardValidation.validateExpiry(form.getExpiry(), YearMonth.now());
        if (expiry.isEmpty()) {
            return formError("Datum važenja (MM/YY) nije ispravan.");
        }
        if (!CardValidation.validateSecurityCode(form.getSecurityCode(), brand.get())) {
            return formError("Sigurnosni kod nije ispravan.");
        }
        if (!CardValidation.validateHolderName(form.getHolderName())) {
            return formError("Ime vlasnika kartice nije ispravno.");
        }

        if (!paymentRequest.tryConsumeAttempt()) {
            // Concurrent double-click lost the race to consume the single allowed attempt.
            return new SubmissionResult(Outcome.REDIRECT, null, notifier.returnUrl(paymentId));
        }

        String panDigits = form.getPan().replace(" ", "");
        String panLast4 = panDigits.substring(panDigits.length() - 4);
        String cvvHash = Hashes.sha256Hex(form.getSecurityCode());
        var card = cards.lockByPanHash(Hashes.sha256Hex(panDigits))
                .filter(candidate -> candidate.matches(expiry.get().getMonthValue(), expiry.get().getYear(), cvvHash));
        UUID globalTransactionId = UUID.randomUUID();
        Instant acquirerTimestamp = Instant.now();

        if (card.isPresent() && card.get().getAccount().reserve(paymentRequest.getAmount(), paymentRequest.getCurrency())) {
            paymentRequest.succeed(card.get(), globalTransactionId, acquirerTimestamp);
        } else {
            paymentRequest.fail(panLast4, brand.get(), globalTransactionId, acquirerTimestamp);
        }

        notifier.notifyPsp(paymentRequest);
        return new SubmissionResult(Outcome.REDIRECT, null, notifier.returnUrl(paymentId));
    }

    private boolean isUsable(PaymentRequest paymentRequest) {
        return paymentRequest != null && paymentRequest.getChannel() == PaymentChannel.CARD
                && paymentRequest.getStatus() == PaymentRequestStatus.PENDING
                && !paymentRequest.isAttemptUsed() && !paymentRequest.isExpired(Instant.now());
    }

    private SubmissionResult formError(String message) {
        return new SubmissionResult(Outcome.FORM_ERROR, message, null);
    }

    record FormView(java.math.BigDecimal amount, String currency, boolean closed, String closedReason) {
    }

    enum Outcome {
        REDIRECT, FORM_ERROR, CLOSED
    }

    record SubmissionResult(Outcome outcome, String errorMessage, String redirectUrl) {
    }
}
