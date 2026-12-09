package rs.sep.psp.merchant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import java.util.regex.Pattern;

@Entity
@Table(name = "merchant_integrations")
public class MerchantIntegration {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private static final Pattern SHA_256_HEX = Pattern.compile("[0-9a-f]{64}");

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "merchant_id", nullable = false, unique = true, updatable = false)
    private Merchant merchant;

    @Column(nullable = false, unique = true, length = 80)
    private String apiKeyId;

    @Column(nullable = false, length = 64)
    private String apiKeyHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private IntegrationStatus status;

    @Column(nullable = false, length = 2048)
    private String callbackUrl;

    @Column(nullable = false, length = 2048)
    private String successUrl;

    @Column(nullable = false, length = 2048)
    private String failedUrl;

    @Column(nullable = false, length = 2048)
    private String errorUrl;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    protected MerchantIntegration() {
    }

    public MerchantIntegration(Merchant merchant, String apiKeyId, String apiKeyHash,
                               String callbackUrl, String successUrl, String failedUrl, String errorUrl) {
        if (apiKeyHash == null || !SHA_256_HEX.matcher(apiKeyHash).matches()) {
            throw new IllegalArgumentException("Expected a lowercase SHA-256 digest");
        }
        this.merchant = merchant;
        this.apiKeyId = apiKeyId;
        this.apiKeyHash = apiKeyHash;
        this.status = IntegrationStatus.ACTIVE;
        updateUrls(callbackUrl, successUrl, failedUrl, errorUrl);
        this.createdAt = Instant.now();
    }

    void updateUrls(String callbackUrl, String successUrl, String failedUrl, String errorUrl) {
        this.callbackUrl = callbackUrl;
        this.successUrl = successUrl;
        this.failedUrl = failedUrl;
        this.errorUrl = errorUrl;
    }

    public UUID getId() {
        return id;
    }

    public Merchant getMerchant() {
        return merchant;
    }

    public String getApiKeyId() {
        return apiKeyId;
    }

    public String getApiKeyHash() {
        return apiKeyHash;
    }

    public IntegrationStatus getStatus() {
        return status;
    }

    public String getCallbackUrl() {
        return callbackUrl;
    }

    public String getSuccessUrl() {
        return successUrl;
    }

    public String getFailedUrl() {
        return failedUrl;
    }

    public String getErrorUrl() {
        return errorUrl;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
