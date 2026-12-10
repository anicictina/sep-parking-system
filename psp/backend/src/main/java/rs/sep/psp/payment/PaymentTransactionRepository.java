package rs.sep.psp.payment;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Limit;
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

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from PaymentTransaction t where t.stan = :stan")
    Optional<PaymentTransaction> lockByStan(String stan);

    /** Transactions handed over to the acquirer with {@code method} whose final status is still unknown. */
    @Query("""
            select new rs.sep.psp.payment.PendingAcquirerPayment(t.stan, t.pspTimestamp)
            from PaymentTransaction t
            where t.status = rs.sep.psp.payment.PaymentTransactionStatus.PENDING
              and t.paymentMethod.code = :method
              and t.stan is not null
              and t.pspTimestamp is not null
              and t.pspTimestamp > :notBefore
            order by t.pspTimestamp
            """)
    List<PendingAcquirerPayment> findPendingAcquirerPayments(PaymentMethodCode method, Instant notBefore, Limit limit);
}
