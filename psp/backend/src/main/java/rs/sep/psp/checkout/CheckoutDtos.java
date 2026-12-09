package rs.sep.psp.checkout;

import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import rs.sep.psp.payment.PaymentMethodCode;

final class CheckoutDtos {

    private CheckoutDtos() {
    }

    record CheckoutView(UUID transactionId, String merchantName, BigDecimal amount, String currency, String status,
                        List<PaymentMethodCode> offeredMethods) {
    }

    record SelectMethodRequest(@NotNull PaymentMethodCode code) {
    }

    record CheckoutSelection(String redirectUrl) {
    }
}
