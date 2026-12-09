package rs.sep.psp.merchantapi;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

final class PaymentInitializationDtos {

    private PaymentInitializationDtos() {
    }

    /** Spec. tabela 1: AMOUNT, CURRENCY, MERCHANT_ORDER_ID, MERCHANT_TIMESTAMP. MERCHANT_ID / API_KEY travel as
     * headers and SUCCESS_URL / FAILED_URL / ERROR_URL are the ones already configured on the integration. */
    record InitializeTransactionRequest(
            @NotNull @DecimalMin(value = "0.01") @Digits(integer = 15, fraction = 4) BigDecimal amount,
            @NotBlank @Pattern(regexp = "^[A-Z]{3}$") String currency,
            @NotBlank @Size(max = 128) String merchantOrderId,
            @NotNull Instant merchantTimestamp) {
    }

    record TransactionInitialized(UUID transactionId, String status, String checkoutUrl, Instant expiresAt) {
    }

    record TransactionStatusResponse(String merchantOrderId, String status, String globalTransactionId, Instant updatedAt) {
    }
}
