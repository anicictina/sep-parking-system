package rs.sep.psp.merchant;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import rs.sep.psp.payment.PaymentMethodCode;

public final class MerchantRegistrationDtos {

    private MerchantRegistrationDtos() {
    }

    public record RegistrationRequest(
            @NotBlank @Size(max = 160) String name,
            @NotBlank @Email @Size(max = 254) String email,
            PaymentMethodCode initialPaymentMethod) {
    }

    public record RegistrationResponse(UUID merchantId, UUID userId, String name, String email,
                                       PaymentMethodCode initialPaymentMethod, String temporaryPassword) {

        @Override
        public String toString() {
            return "RegistrationResponse[merchantId=" + merchantId + ", userId=" + userId + "]";
        }
    }
}
