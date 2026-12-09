package rs.sep.bank.payment;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

final class PspPaymentDtos {

    private PspPaymentDtos() {
    }

    /** Spec. tabela 2. */
    record InitializePaymentRequest(
            @NotBlank String merchantId,
            @NotNull @DecimalMin(value = "0.01") @Digits(integer = 15, fraction = 4) BigDecimal amount,
            @NotBlank @Pattern(regexp = "^[A-Z]{3}$") String currency,
            @NotBlank String stan,
            @NotNull Instant pspTimestamp) {
    }

    record PaymentInitialized(String paymentId, String paymentUrl) {
    }

    record PaymentStatusResponse(String stan, String paymentId, String status, UUID globalTransactionId,
                                 Instant acquirerTimestamp) {
    }
}
