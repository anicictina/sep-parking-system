package rs.sep.psp.payment;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface MerchantPaymentMethodRepository extends JpaRepository<MerchantPaymentMethod, UUID> {

    @Query("select subscription from MerchantPaymentMethod subscription join fetch subscription.paymentMethod "
            + "where subscription.merchant.id = :merchantId")
    List<MerchantPaymentMethod> findSubscriptions(UUID merchantId);

    Optional<MerchantPaymentMethod> findByMerchantIdAndPaymentMethodCode(UUID merchantId, PaymentMethodCode code);

    @Query("""
            select method
            from MerchantPaymentMethod subscription
            join subscription.paymentMethod method
            where subscription.merchant.id = :merchantId
              and subscription.active = true
              and method.available = true
            order by method.code
            """)
    List<PaymentMethod> findOfferedMethods(UUID merchantId);

    long countByMerchantIdAndActiveTrueAndPaymentMethodAvailableTrue(UUID merchantId);
}
