package rs.sep.psp.merchantapi;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import rs.sep.psp.merchant.IntegrationStatus;
import rs.sep.psp.merchant.MerchantIntegrationRepository;
import rs.sep.psp.web.PortalApiException;

/** Authenticates MERCHANT_ID / API_KEY headers (spec. tabela 1) against an active integration. */
@Component
class MerchantApiKeyAuthenticator {

    private final MerchantIntegrationRepository integrations;

    MerchantApiKeyAuthenticator(MerchantIntegrationRepository integrations) {
        this.integrations = integrations;
    }

    UUID authenticate(String apiKeyId, String apiKeySecret) {
        if (apiKeyId == null || apiKeyId.isBlank() || apiKeySecret == null || apiKeySecret.isBlank()) {
            throw unauthorized();
        }
        var integration = integrations.findByApiKeyIdAndStatus(apiKeyId, IntegrationStatus.ACTIVE)
                .orElseThrow(MerchantApiKeyAuthenticator::unauthorized);
        if (!MessageDigest.isEqual(
                hash(apiKeySecret).getBytes(StandardCharsets.US_ASCII),
                integration.getApiKeyHash().getBytes(StandardCharsets.US_ASCII))) {
            throw unauthorized();
        }
        return integration.getMerchant().getId();
    }

    private static String hash(String secret) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(secret.getBytes(StandardCharsets.US_ASCII));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable.", exception);
        }
    }

    private static PortalApiException unauthorized() {
        return new PortalApiException(HttpStatus.UNAUTHORIZED, "invalid_api_key", "Merchant API credentials are invalid.");
    }
}
