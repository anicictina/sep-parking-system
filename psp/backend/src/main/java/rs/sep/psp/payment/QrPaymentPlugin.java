package rs.sep.psp.payment;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.HexFormat;
import org.springframework.stereotype.Component;
import rs.sep.psp.acquirer.AcquirerClient;

/**
 * IPS QR payments via the Acquirer bank (spec. "2. Plaćanje QR kodom"). The flow equals the card flow except for
 * korak 4, so the bank receives the same table-2 request and its PAYMENT_URL shows the NBS IPS QR code. The final
 * status reaches the PSP through the bank's notification and, independently, through {@code QrStatusPoller}.
 */
@Component
class QrPaymentPlugin implements PaymentMethodPlugin {

    private final AcquirerClient acquirer;
    private final SecureRandom random = new SecureRandom();

    QrPaymentPlugin(AcquirerClient acquirer) {
        this.acquirer = acquirer;
    }

    @Override
    public PaymentMethodCode code() {
        return PaymentMethodCode.QR;
    }

    @Override
    public String start(PaymentTransaction transaction, PaymentMethod method) {
        String stan = generateStan();
        Instant pspTimestamp = Instant.now();
        var result = acquirer.initializeQrPayment(stan, pspTimestamp, transaction.getAmount(), transaction.getCurrency());
        transaction.selectMethod(method, stan, pspTimestamp, result.paymentId(), result.paymentUrl());
        return result.paymentUrl();
    }

    private String generateStan() {
        byte[] bytes = new byte[16];
        random.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }
}
