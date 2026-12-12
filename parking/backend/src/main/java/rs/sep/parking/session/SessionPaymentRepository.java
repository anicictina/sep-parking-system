package rs.sep.parking.session;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface SessionPaymentRepository extends JpaRepository<SessionPayment, UUID> {

    Optional<SessionPayment> findByMerchantOrderId(String merchantOrderId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from SessionPayment p where p.merchantOrderId = :merchantOrderId")
    Optional<SessionPayment> lockByMerchantOrderId(String merchantOrderId);
}
