package rs.sep.bank.payment;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface PaymentRequestRepository extends JpaRepository<PaymentRequest, UUID> {

    Optional<PaymentRequest> findByStan(String stan);

    Optional<PaymentRequest> findByPaymentId(String paymentId);

    Optional<PaymentRequest> findByQrReference(String qrReference);

    boolean existsByQrReference(String qrReference);

    List<PaymentRequest> findTop20ByPayerAccount_IdOrderByUpdatedAtDesc(UUID payerAccountId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from PaymentRequest p where p.paymentId = :paymentId")
    Optional<PaymentRequest> lockByPaymentId(String paymentId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from PaymentRequest p where p.qrReference = :qrReference")
    Optional<PaymentRequest> lockByQrReference(String qrReference);
}
