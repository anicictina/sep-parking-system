package rs.sep.psp.acquirer;

import java.time.Instant;

/** The bank's answer to a status query by MERCHANT_ID + STAN + PSP_TIMESTAMP (spec. tabela 2). */
public record AcquirerPaymentStatus(String stan, String paymentId, String status, String globalTransactionId,
                                    Instant acquirerTimestamp) {
}
