package rs.sep.psp.payment;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.HexFormat;
import org.springframework.stereotype.Component;
import rs.sep.psp.acquirer.AcquirerClient;

/** Card payments via the Acquirer bank (spec. "1. Plaćanje platnom karticom"). */
@Component
class CardPaymentPlugin implements PaymentMethodPlugin {

    private final AcquirerClient acquirer;
    private final SecureRandom random = new SecureRandom();

    CardPaymentPlugin(AcquirerClient acquirer) {
        this.acquirer = acquirer;
    }

    @Override
    public PaymentMethodCode code() {
        return PaymentMethodCode.CARD;
    }

    @Override
    public String start(PaymentTransaction transaction, PaymentMethod method) {
        String stan = generateStan();
        Instant pspTimestamp = Instant.now();
        var result = acquirer.initializePayment(stan, pspTimestamp, transaction.getAmount(), transaction.getCurrency());
        transaction.selectMethod(method, stan, pspTimestamp, result.paymentId(), result.paymentUrl());
        return result.paymentUrl();
    }

    private String generateStan() {
        byte[] bytes = new byte[16];
        random.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }
}
