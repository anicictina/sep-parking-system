package rs.sep.parking.session;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Spec: "Nakon uspesnog placanja sistem aktivira parking sesiju... Neuspesno ili nedovrseno placanje ne sme
 * aktivirati parking sesiju." Sesija zato pocinje kao PENDING_PAYMENT i prelazi u ACTIVE iskljucivo preko
 * {@link #activate}, pozvano tek posto je placanje potvrdjeno (SessionService). */
@Entity
@Table(name = "parking_sessions")
public class ParkingSession {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "vehicle_id", nullable = false)
    private UUID vehicleId;

    @Column(name = "zone_id", nullable = false)
    private UUID zoneId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ParkingSessionStatus status;

    @Column(name = "requested_duration_minutes", nullable = false)
    private int requestedDurationMinutes;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal amount;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(name = "starts_at")
    private Instant startsAt;

    @Column(name = "ends_at")
    private Instant endsAt;

    @Column(name = "extension_count", nullable = false)
    private int extensionCount;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ParkingSession() {
    }

    private ParkingSession(UUID userId, UUID vehicleId, UUID zoneId, int requestedDurationMinutes, BigDecimal amount,
                           String currency, Instant now) {
        this.userId = userId;
        this.vehicleId = vehicleId;
        this.zoneId = zoneId;
        this.status = ParkingSessionStatus.PENDING_PAYMENT;
        this.requestedDurationMinutes = requestedDurationMinutes;
        this.amount = amount;
        this.currency = currency;
        this.extensionCount = 0;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public static ParkingSession create(UUID userId, UUID vehicleId, UUID zoneId, int requestedDurationMinutes,
                                        BigDecimal amount, String currency, Instant now) {
        return new ParkingSession(userId, vehicleId, zoneId, requestedDurationMinutes, amount, currency, now);
    }

    /** Spec. korak posle uspesnog placanja: aktivira sesiju i upisuje pocetak/kraj parkiranja. Nema efekta ako
     * sesija vise nije PENDING_PAYMENT (idempotentnost prilikom dvostrukog obradjivanja potvrde). */
    public void activate(Instant now) {
        if (status != ParkingSessionStatus.PENDING_PAYMENT) {
            return;
        }
        this.status = ParkingSessionStatus.ACTIVE;
        this.startsAt = now;
        this.endsAt = now.plusSeconds(requestedDurationMinutes * 60L);
        this.updatedAt = now;
    }

    public void markPaymentFailed(Instant now) {
        if (status != ParkingSessionStatus.PENDING_PAYMENT) {
            return;
        }
        this.status = ParkingSessionStatus.PAYMENT_FAILED;
        this.updatedAt = now;
    }

    public UUID getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
    }

    public UUID getVehicleId() {
        return vehicleId;
    }

    public UUID getZoneId() {
        return zoneId;
    }

    public ParkingSessionStatus getStatus() {
        return status;
    }

    public int getRequestedDurationMinutes() {
        return requestedDurationMinutes;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public String getCurrency() {
        return currency;
    }

    public Instant getStartsAt() {
        return startsAt;
    }

    public Instant getEndsAt() {
        return endsAt;
    }

    public int getExtensionCount() {
        return extensionCount;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
