package rs.sep.psp.payment;

import java.time.Instant;

/** STAN + PSP_TIMESTAMP of a transaction whose final status must be checked with the acquirer. */
public record PendingAcquirerPayment(String stan, Instant pspTimestamp) {
}
