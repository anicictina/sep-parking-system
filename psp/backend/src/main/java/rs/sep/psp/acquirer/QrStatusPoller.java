package rs.sep.psp.acquirer;

import java.time.Duration;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Limit;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import rs.sep.psp.payment.PaymentMethodCode;
import rs.sep.psp.payment.PaymentTransactionRepository;
import rs.sep.psp.web.PortalApiException;

/**
 * Spec. "2. Plaćanje QR kodom": "PSP mora imati mehanizam kojim proverava konačan status QR transakcije i
 * obaveštava parking sistem". A QR code is paid from a phone, away from the customer's browser, so the PSP does
 * not rely on the bank's push notification alone: it periodically asks the bank for the status of every pending
 * QR transaction (by MERCHANT_ID + STAN + PSP_TIMESTAMP) and finalizes it, then notifies the merchant.
 */
@Component
class QrStatusPoller {

    private static final Logger log = LoggerFactory.getLogger(QrStatusPoller.class);
    private static final Duration LOOKBACK = Duration.ofDays(1);

    private final PaymentTransactionRepository transactions;
    private final AcquirerClient acquirer;
    private final AcquirerCallbackService callbacks;
    private final int batchSize;

    QrStatusPoller(PaymentTransactionRepository transactions, AcquirerClient acquirer, AcquirerCallbackService callbacks,
                   @Value("${psp.qr.status-poll-batch-size:100}") int batchSize) {
        this.transactions = transactions;
        this.acquirer = acquirer;
        this.callbacks = callbacks;
        this.batchSize = batchSize;
    }

    @Scheduled(initialDelayString = "${psp.qr.status-poll-interval:5s}",
            fixedDelayString = "${psp.qr.status-poll-interval:5s}")
    void poll() {
        var pending = transactions.findPendingAcquirerPayments(PaymentMethodCode.QR, Instant.now().minus(LOOKBACK),
                Limit.of(batchSize));
        for (var payment : pending) {
            try {
                // The bank is called outside any database transaction; only the update below locks the row.
                var status = acquirer.queryStatus(payment.stan(), payment.pspTimestamp());
                if (callbacks.reconcile(status)) {
                    log.info("QR transaction with STAN {} finalized by status check: {}", payment.stan(), status.status());
                }
            } catch (PortalApiException exception) {
                // Bank temporarily unavailable: the next run retries.
                log.debug("QR status check for STAN {} failed: {}", payment.stan(), exception.getMessage());
            } catch (RuntimeException exception) {
                log.warn("QR status check for STAN {} failed", payment.stan(), exception);
            }
        }
    }
}
