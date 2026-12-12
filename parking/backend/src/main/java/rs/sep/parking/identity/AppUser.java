package rs.sep.parking.identity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

@Entity
@Table(name = "app_users")
public class AppUser {

    private static final Pattern BCRYPT = Pattern.compile("\\{bcrypt}\\$2[aby]\\$[0-9]{2}\\$[./A-Za-z0-9]{53}");
    static final int DEFAULT_NOTIFY_MINUTES_BEFORE_EXPIRY = 5;

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, unique = true, length = 254)
    private String email;

    @Column(nullable = false, length = 255)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private AppUserStatus status;

    @Column(nullable = false)
    private long credentialVersion;

    @Column(nullable = false)
    private int notifyMinutesBeforeExpiry;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    protected AppUser() {
    }

    private AppUser(String email, String passwordHash) {
        this.email = email.strip().toLowerCase(Locale.ROOT);
        this.passwordHash = requirePasswordHash(passwordHash);
        this.status = AppUserStatus.ACTIVE;
        this.notifyMinutesBeforeExpiry = DEFAULT_NOTIFY_MINUTES_BEFORE_EXPIRY;
        this.createdAt = Instant.now();
    }

    public static AppUser register(String email, String passwordHash) {
        return new AppUser(email, passwordHash);
    }

    public void changeNotifyMinutesBeforeExpiry(int minutes) {
        if (minutes <= 0) {
            throw new IllegalArgumentException("notifyMinutesBeforeExpiry must be positive");
        }
        this.notifyMinutesBeforeExpiry = minutes;
    }

    private static String requirePasswordHash(String value) {
        if (value == null || !BCRYPT.matcher(value).matches()) {
            throw new IllegalArgumentException("Expected a {bcrypt}-prefixed password hash");
        }
        return value;
    }

    public UUID getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public AppUserStatus getStatus() {
        return status;
    }

    public long getCredentialVersion() {
        return credentialVersion;
    }

    public int getNotifyMinutesBeforeExpiry() {
        return notifyMinutesBeforeExpiry;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
