package rs.sep.parking.vehicle;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

@Entity
@Table(name = "vehicles")
public class Vehicle {

    private static final Pattern LICENSE_PLATE = Pattern.compile("^[A-Z0-9-]{2,16}$");

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "license_plate", nullable = false, length = 16)
    private String licensePlate;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    protected Vehicle() {
    }

    private Vehicle(UUID userId, String licensePlate) {
        this.userId = userId;
        this.licensePlate = normalize(licensePlate);
        this.createdAt = Instant.now();
    }

    public static Vehicle register(UUID userId, String licensePlate) {
        return new Vehicle(userId, licensePlate);
    }

    static String normalize(String licensePlate) {
        String normalized = licensePlate.strip().toUpperCase(Locale.ROOT).replace(' ', '-');
        if (!LICENSE_PLATE.matcher(normalized).matches()) {
            throw new IllegalArgumentException("Invalid license plate format");
        }
        return normalized;
    }

    public UUID getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
    }

    public String getLicensePlate() {
        return licensePlate;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
