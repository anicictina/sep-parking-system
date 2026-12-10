package rs.sep.bank.qr;

import java.math.BigDecimal;

/**
 * Content of an NBS IPS QR code of type "PR" (payment to a payee, scannable by any mBanking app).
 *
 * @param payeeAccount 18-digit payee account number (tag R)
 * @param payeeName    payee name and address, up to 70 characters (tag N)
 * @param amount       amount in RSD (tag I)
 * @param payerName    optional payer name and address (tag P)
 * @param paymentCode  3-digit payment code, first digit 1 or 2 (tag SF)
 * @param purpose      optional payment purpose, up to 35 characters (tag S)
 * @param reference    optional payment reference "model + poziv na broj", up to 25 characters (tag RO)
 */
public record IpsQrCode(String payeeAccount, String payeeName, BigDecimal amount, String payerName,
                        String paymentCode, String purpose, String reference) {
}
