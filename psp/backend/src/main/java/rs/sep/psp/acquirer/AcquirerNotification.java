package rs.sep.psp.acquirer;

import java.time.Instant;

/** Spec. korak 6: STAN, GLOBAL_TRANSACTION_ID, ACQUIRER_TIMESTAMP i konačan status transakcije. */
record AcquirerNotification(String stan, String paymentId, String status, String globalTransactionId,
                            Instant acquirerTimestamp) {

    @Override
    public String toString() {
        return "AcquirerNotification[stan=" + stan + ", paymentId=" + paymentId + ", status=" + status + "]";
    }
}
