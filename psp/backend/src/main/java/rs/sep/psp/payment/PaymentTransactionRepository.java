package rs.sep.psp.payment;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface PaymentTransactionRepository extends JpaRepository<PaymentTransaction, UUID> {

    Optional<PaymentTransaction> findByMerchantIdAndMerchantOrderId(UUID merchantId, String merchantOrderId);

    Optional<PaymentTransaction> findByCheckoutToken(String checkoutToken);

    Optional<PaymentTransaction> findByPaymentId(String paymentId);

    Optional<PaymentTransaction> findByStan(String stan);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from PaymentTransaction t where t.checkoutToken = :checkoutToken")
    Optional<PaymentTransaction> lockByCheckoutToken(String checkoutToken);
}
