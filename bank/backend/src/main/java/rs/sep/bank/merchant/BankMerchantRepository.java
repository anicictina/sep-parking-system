package rs.sep.bank.merchant;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BankMerchantRepository extends JpaRepository<BankMerchant, UUID> {

    Optional<BankMerchant> findByMerchantId(String merchantId);
}
