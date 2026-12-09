package rs.sep.psp.merchant;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rs.sep.psp.audit.AuditEventType;
import rs.sep.psp.audit.AuditOutcome;
import rs.sep.psp.audit.PortalAuditService;
import rs.sep.psp.identity.PortalPrincipal;
import rs.sep.psp.merchant.MerchantIntegrationDtos.IntegrationResponse;
import rs.sep.psp.merchant.MerchantIntegrationDtos.IntegrationUrls;
import rs.sep.psp.merchant.MerchantIntegrationDtos.IssuedIntegration;
import rs.sep.psp.web.PortalApiException;

@Service
class MerchantIntegrationService {

    private final MerchantRepository merchants;
    private final MerchantIntegrationRepository integrations;
    private final PortalAuditService audit;
    private final SecureRandom random = new SecureRandom();

    MerchantIntegrationService(MerchantRepository merchants, MerchantIntegrationRepository integrations,
                               PortalAuditService audit) {
        this.merchants = merchants;
        this.integrations = integrations;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public IntegrationResponse status(UUID merchantId) {
        return integrations.findByMerchantId(merchantId).map(this::response)
                .orElseGet(() -> new IntegrationResponse(merchantId, "NOT_CONFIGURED", null, null, null));
    }

    @Transactional
    public IssuedIntegration issue(PortalPrincipal principal, IntegrationUrls urls) {
        validateUrls(urls);
        UUID merchantId = principal.merchantId();
        var merchant = lockMerchant(merchantId);
        if (integrations.findByMerchantId(merchantId).isPresent()) {
            throw new PortalApiException(HttpStatus.CONFLICT, "integration_exists", "Integration already exists.");
        }

        byte[] randomBytes = new byte[32];
        random.nextBytes(randomBytes);
        String secret = Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);
        var integration = integrations.save(new MerchantIntegration(merchant, UUID.randomUUID().toString(),
                hash(secret), urls.callbackUrl(), urls.successUrl(), urls.failedUrl(), urls.errorUrl()));
        audit.record(AuditEventType.INTEGRATION_KEY_CHANGE, AuditOutcome.SUCCESS, principal.id(), merchantId);
        return new IssuedIntegration(response(integration), secret);
    }

    @Transactional
    public IntegrationResponse configure(UUID merchantId, IntegrationUrls urls) {
        validateUrls(urls);
        lockMerchant(merchantId);
        var integration = integrations.findByMerchantId(merchantId).orElseThrow(() ->
                new PortalApiException(HttpStatus.NOT_FOUND, "integration_not_found", "Integration was not found."));
        integration.updateUrls(urls.callbackUrl(), urls.successUrl(), urls.failedUrl(), urls.errorUrl());
        return response(integration);
    }

    private Merchant lockMerchant(UUID merchantId) {
        return merchants.lockById(merchantId).orElseThrow(() ->
                new PortalApiException(HttpStatus.NOT_FOUND, "merchant_not_found", "Merchant was not found."));
    }

    private IntegrationResponse response(MerchantIntegration integration) {
        var urls = new IntegrationUrls(integration.getCallbackUrl(), integration.getSuccessUrl(),
                integration.getFailedUrl(), integration.getErrorUrl());
        return new IntegrationResponse(integration.getMerchant().getId(), integration.getStatus().name(),
                integration.getApiKeyId(), urls, integration.getCreatedAt());
    }

    private void validateUrls(IntegrationUrls urls) {
        for (String value : List.of(urls.callbackUrl(), urls.successUrl(), urls.failedUrl(), urls.errorUrl())) {
            try {
                URI uri = URI.create(value);
                if ("https".equalsIgnoreCase(uri.getScheme()) && uri.getHost() != null
                        && uri.getRawUserInfo() == null && uri.getRawFragment() == null
                        && (uri.getPort() == -1 || uri.getPort() > 0 && uri.getPort() <= 65535)) {
                    continue;
                }
            } catch (IllegalArgumentException ignored) {
                // Avoid passing submitted URLs to the error response or application logs.
            }
            throw new PortalApiException(HttpStatus.BAD_REQUEST, "invalid_integration_url",
                    "Use absolute HTTPS URLs without user info or fragments.");
        }
    }

    private String hash(String secret) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(secret.getBytes(StandardCharsets.US_ASCII));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable.", exception);
        }
    }
}
