package rs.sep.psp.merchant;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MerchantIntegrationRepository extends JpaRepository<MerchantIntegration, UUID> {

    Optional<MerchantIntegration> findByMerchantId(UUID merchantId);

    Optional<MerchantIntegration> findByApiKeyIdAndStatus(String apiKeyId, IntegrationStatus status);
}
