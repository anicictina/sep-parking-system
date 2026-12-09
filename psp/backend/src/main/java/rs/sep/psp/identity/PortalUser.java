package rs.sep.psp.identity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;
import rs.sep.psp.merchant.Merchant;

@Entity
@Table(name = "portal_users")
public class PortalUser {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private static final Pattern BCRYPT = Pattern.compile(
            "\\{bcrypt}\\$2[aby]\\$[0-9]{2}\\$[./A-Za-z0-9]{53}");

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "merchant_id")
    private Merchant merchant;

    @Column(nullable = false, unique = true, length = 254)
    private String email;

    @Column(nullable = false, length = 255)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private PortalRole role;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private PortalUserStatus status;

    @Column(nullable = false)
    private boolean mustChangePassword;

    @Column(nullable = false)
    private long credentialVersion;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    protected PortalUser() {
    }

    private PortalUser(Merchant merchant, String email, String passwordHash, PortalRole role) {
        this.merchant = merchant;
        this.email = email.strip().toLowerCase(Locale.ROOT);
        this.passwordHash = requirePasswordHash(passwordHash);
        this.role = role;
        this.status = PortalUserStatus.ACTIVE;
        this.mustChangePassword = role == PortalRole.MERCHANT_USER;
        this.createdAt = Instant.now();
    }

    public static PortalUser registerMerchantUser(Merchant merchant, String email, String temporaryPasswordHash) {
        return new PortalUser(Objects.requireNonNull(merchant), email, temporaryPasswordHash, PortalRole.MERCHANT_USER);
    }

    public static PortalUser createSuperAdmin(String email, String passwordHash) {
        return new PortalUser(null, email, passwordHash, PortalRole.SUPER_ADMIN);
    }

    public void changePasswordHash(String newPasswordHash) {
        this.passwordHash = requirePasswordHash(newPasswordHash);
        this.mustChangePassword = false;
        this.credentialVersion++;
    }

    private static String requirePasswordHash(String value) {
        if (value == null || !BCRYPT.matcher(value).matches()) {
            throw new IllegalArgumentException("Expected a {bcrypt}-prefixed password hash");
        }
        return value;
    }

    public boolean isPasswordChangeRequired() {
        return mustChangePassword;
    }

    public long getCredentialVersion() {
        return credentialVersion;
    }

    public UUID getId() {
        return id;
    }

    public Merchant getMerchant() {
        return merchant;
    }

    public String getEmail() {
        return email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public PortalRole getRole() {
        return role;
    }

    public PortalUserStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
