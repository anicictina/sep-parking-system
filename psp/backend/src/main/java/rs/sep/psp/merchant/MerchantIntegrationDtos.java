package rs.sep.psp.merchant;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

final class MerchantIntegrationDtos {

    private MerchantIntegrationDtos() {
    }

    record IntegrationUrls(
            @NotBlank @Size(max = 2048) String callbackUrl,
            @NotBlank @Size(max = 2048) String successUrl,
            @NotBlank @Size(max = 2048) String failedUrl,
            @NotBlank @Size(max = 2048) String errorUrl) {
    }

    record IntegrationResponse(UUID merchantId, String status, String apiKeyId, IntegrationUrls urls, Instant createdAt) {
    }

    record IssuedIntegration(IntegrationResponse integration, String apiSecret) {
        @Override
        public String toString() {
            return "IssuedIntegration[redacted]";
        }
    }
}
