package rs.sep.bank.mobile;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface BankUserRepository extends JpaRepository<BankUser, UUID> {

    Optional<BankUser> findByUsername(String username);

    boolean existsByUsername(String username);
}
