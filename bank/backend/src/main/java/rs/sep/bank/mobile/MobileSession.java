package rs.sep.bank.mobile;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** A signed-in mobile app session. Only the SHA-256 hash of the bearer token is stored. */
@Entity
@Table(name = "mobile_sessions")
class MobileSession {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, unique = true, updatable = false, length = 64)
    private String tokenHash;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "bank_user_id", nullable = false, updatable = false)
    private BankUser user;

    @Column(nullable = false, updatable = false)
    private Instant expiresAt;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    protected MobileSession() {
    }

    MobileSession(String tokenHash, BankUser user, Instant expiresAt) {
        this.tokenHash = tokenHash;
        this.user = user;
        this.expiresAt = expiresAt;
        this.createdAt = Instant.now();
    }

    boolean isExpired(Instant now) {
        return !now.isBefore(expiresAt);
    }

    BankUser getUser() {
        return user;
    }

    Instant getExpiresAt() {
        return expiresAt;
    }
}
