package rs.sep.parking.zone;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalTime;
import java.util.UUID;

/** Zone su referentni podaci (spec: cenovnik, max. trajanje, pravila produzenja) ucitani migracijama/seed-om;
 * KT1 ih samo cita, upravljanje zonama (CRUD od strane operatora) nije u ovom obimu. */
@Entity
@Table(name = "parking_zones")
public class ParkingZone {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, unique = true, length = 32)
    private String code;

    @Column(nullable = false, length = 160)
    private String name;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(name = "price_per_hour", nullable = false, precision = 19, scale = 4)
    private BigDecimal pricePerHour;

    @Column(name = "min_duration_minutes", nullable = false)
    private int minDurationMinutes;

    @Column(name = "max_duration_minutes", nullable = false)
    private int maxDurationMinutes;

    @Column(name = "billing_start_time", nullable = false)
    private LocalTime billingStartTime;

    @Column(name = "billing_end_time", nullable = false)
    private LocalTime billingEndTime;

    @Column(name = "max_extensions", nullable = false)
    private int maxExtensions;

    @Column(name = "extensions_allowed", nullable = false)
    private boolean extensionsAllowed;

    @Column(nullable = false)
    private boolean active;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected ParkingZone() {
    }

    /** Vidljivo u paketu iskljucivo radi konstruisanja fiksture u testovima (ZonePricingTest); produkcioni kod
     * zone uvek ucitava iz baze preko {@link ParkingZoneRepository}. */
    ParkingZone(String code, String name, String currency, BigDecimal pricePerHour, int minDurationMinutes,
                int maxDurationMinutes, LocalTime billingStartTime, LocalTime billingEndTime, int maxExtensions,
                boolean extensionsAllowed, boolean active) {
        this.code = code;
        this.name = name;
        this.currency = currency;
        this.pricePerHour = pricePerHour;
        this.minDurationMinutes = minDurationMinutes;
        this.maxDurationMinutes = maxDurationMinutes;
        this.billingStartTime = billingStartTime;
        this.billingEndTime = billingEndTime;
        this.maxExtensions = maxExtensions;
        this.extensionsAllowed = extensionsAllowed;
        this.active = active;
        this.createdAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public String getCurrency() {
        return currency;
    }

    public BigDecimal getPricePerHour() {
        return pricePerHour;
    }

    public int getMinDurationMinutes() {
        return minDurationMinutes;
    }

    public int getMaxDurationMinutes() {
        return maxDurationMinutes;
    }

    public LocalTime getBillingStartTime() {
        return billingStartTime;
    }

    public LocalTime getBillingEndTime() {
        return billingEndTime;
    }

    public int getMaxExtensions() {
        return maxExtensions;
    }

    public boolean isExtensionsAllowed() {
        return extensionsAllowed;
    }

    public boolean isActive() {
        return active;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
