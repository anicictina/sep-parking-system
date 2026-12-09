package rs.sep.psp.identity;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface PortalUserRepository extends JpaRepository<PortalUser, UUID> {

    Optional<PortalUser> findByEmail(String email);

    boolean existsByEmail(String email);

    boolean existsByRole(PortalRole role);

    List<PortalUser> findByMerchantIdOrderByEmailAsc(UUID merchantId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select user from PortalUser user where user.id = :id")
    Optional<PortalUser> lockById(UUID id);
}
