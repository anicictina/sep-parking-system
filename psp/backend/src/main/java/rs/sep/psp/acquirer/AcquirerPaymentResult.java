package rs.sep.psp.acquirer;

/** PAYMENT_URL and PAYMENT_ID returned by the acquiring bank when a card payment is started (spec. table 2). */
public record AcquirerPaymentResult(String paymentId, String paymentUrl) {
}
