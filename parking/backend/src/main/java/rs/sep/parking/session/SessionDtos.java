package rs.sep.parking.session;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public final class SessionDtos {

    private SessionDtos() {
    }

    public record StartSessionRequest(@NotNull UUID vehicleId, @NotNull UUID zoneId,
                                      @Positive @Max(7 * 24 * 60) int durationMinutes) {
    }

    public record StartSessionResponse(UUID sessionId, String checkoutUrl) {
    }

    public record SessionResponse(UUID id, ParkingSessionStatus status, String zoneCode, String zoneName,
                                  String licensePlate, BigDecimal amount, String currency,
                                  int requestedDurationMinutes, Instant startsAt, Instant endsAt, Instant createdAt) {
    }

    /** Odgovor za javnu "by-order" rutu koju poziva rezultat stranica posle PSP redirecta - spec: "ne sme
     * oslanjati se iskljucivo na redirect korisnika", pa status uvek dolazi iz baze/PSP-a, nikad iz query
     * parametara redirecta. */
    public record SessionResultResponse(String merchantOrderId, SessionPaymentStatus paymentStatus,
                                        ParkingSessionStatus sessionStatus, String zoneCode, String zoneName,
                                        String licensePlate, BigDecimal amount, String currency, Instant startsAt,
                                        Instant endsAt) {
    }
}
