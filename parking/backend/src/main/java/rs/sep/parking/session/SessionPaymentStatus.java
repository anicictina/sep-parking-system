package rs.sep.parking.session;

/** Ogledalo PSP-ovog rs.sep.psp.payment.PaymentTransactionStatus - isti nazivi radi direktnog mapiranja
 * statusa koji PSP vraca (GET /api/payments/{merchantOrderId}). */
public enum SessionPaymentStatus {
    PENDING,
    SUCCEEDED,
    FAILED,
    CANCELED,
    ERROR,
    EXPIRED
}
