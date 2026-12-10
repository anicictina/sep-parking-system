package rs.sep.bank.mobile;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface MobileSessionRepository extends JpaRepository<MobileSession, UUID> {

    Optional<MobileSession> findByTokenHash(String tokenHash);

    @Modifying
    @Query("delete from MobileSession s where s.tokenHash = :tokenHash")
    void deleteByTokenHash(String tokenHash);

    @Modifying
    @Query("delete from MobileSession s where s.expiresAt < :now")
    int deleteExpired(Instant now);
}
