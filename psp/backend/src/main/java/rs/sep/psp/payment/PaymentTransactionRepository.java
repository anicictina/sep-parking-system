package rs.sep.psp.payment;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.repository.Repository;

public interface PaymentTransactionRepository extends Repository<PaymentTransaction, UUID> {

    Optional<PaymentTransaction> findByMerchantIdAndMerchantOrderId(UUID merchantId, String merchantOrderId);
}
