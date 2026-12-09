package rs.sep.psp.payment;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.repository.Repository;

public interface PaymentMethodRepository extends Repository<PaymentMethod, UUID> {

    List<PaymentMethod> findAllByOrderByCodeAsc();

    Optional<PaymentMethod> findByCode(PaymentMethodCode code);
}
