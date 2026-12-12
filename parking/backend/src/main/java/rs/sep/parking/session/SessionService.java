package rs.sep.parking.session;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rs.sep.parking.pspclient.PspClient;
import rs.sep.parking.pspclient.PspDtos.PspTransactionStatus;
import rs.sep.parking.session.SessionDtos.SessionResponse;
import rs.sep.parking.session.SessionDtos.SessionResultResponse;
import rs.sep.parking.session.SessionDtos.StartSessionRequest;
import rs.sep.parking.session.SessionDtos.StartSessionResponse;
import rs.sep.parking.vehicle.Vehicle;
import rs.sep.parking.vehicle.VehicleRepository;
import rs.sep.parking.web.ParkingApiException;
import rs.sep.parking.zone.ParkingZone;
import rs.sep.parking.zone.ZoneService;

@Service
public class SessionService {

    private final ParkingSessionRepository sessions;
    private final SessionPaymentRepository payments;
    private final VehicleRepository vehicles;
    private final ZoneService zoneService;
    private final PspClient pspClient;
    private final Clock clock;

    SessionService(ParkingSessionRepository sessions, SessionPaymentRepository payments, VehicleRepository vehicles,
                   ZoneService zoneService, PspClient pspClient, Clock clock) {
        this.sessions = sessions;
        this.payments = payments;
        this.vehicles = vehicles;
        this.zoneService = zoneService;
        this.pspClient = pspClient;
        this.clock = clock;
    }

    /** Spec: pokretanje parking sesije izborom zone/lokacije, vozila i trajanja - sprecava pokretanje suprotno
     * pravilima zone (ZoneService), racuna cenu i inicijalizuje transakciju kod PSP-a. Ako PSP poziv ne uspe,
     * cela transakcija (sesija + placanje) se vraca unazad - nema "siroceta" bez prateceg PSP naloga. */
    @Transactional
    public StartSessionResponse start(UUID userId, StartSessionRequest request) {
        Vehicle vehicle = vehicles.findByIdAndUserId(request.vehicleId(), userId)
                .orElseThrow(() -> new ParkingApiException(HttpStatus.NOT_FOUND, "vehicle_not_found",
                        "Vehicle was not found."));
        ParkingZone zone = zoneService.requireActiveZone(request.zoneId());
        var amount = zoneService.validateAndPrice(zone, request.durationMinutes());

        Instant now = Instant.now(clock);
        var session = sessions.save(ParkingSession.create(userId, vehicle.getId(), zone.getId(),
                request.durationMinutes(), amount, zone.getCurrency(), now));
        String merchantOrderId = UUID.randomUUID().toString();
        payments.save(SessionPayment.initial(session.getId(), merchantOrderId, amount, zone.getCurrency(), now));

        var initialized = pspClient.initializeTransaction(amount, zone.getCurrency(), merchantOrderId, now);
        return new StartSessionResponse(session.getId(), initialized.checkoutUrl());
    }

    public List<SessionResponse> listActive(UUID userId) {
        return sessions.findByUserIdAndStatusOrderByEndsAtAsc(userId, ParkingSessionStatus.ACTIVE).stream()
                .map(this::toResponse).toList();
    }

    public List<SessionResponse> listHistory(UUID userId) {
        return sessions.findByUserIdOrderByCreatedAtDesc(userId).stream().map(this::toResponse).toList();
    }

    public SessionResponse get(UUID userId, UUID sessionId) {
        var session = sessions.findByIdAndUserId(sessionId, userId)
                .orElseThrow(() -> new ParkingApiException(HttpStatus.NOT_FOUND, "session_not_found",
                        "Parking session was not found."));
        return toResponse(session);
    }

    /** Pokrenuto i javnim PSP callback-om (koji ne nosi nikakav potpis danas - vidi SessionCallbackController) i
     * javnom "by-order" rutom za rezultat stranicu. U oba slucaja se status ne cita iz poruke/redirecta vec se
     * potvrdjuje direktno kod PSP-a preko autentifikovanog {@code GET /api/payments/{merchantOrderId}} - time
     * callback telo postaje samo "probudi se i proveri", a ne izvor istine. */
    @Transactional
    public SessionResultResponse reconcileAndGet(String merchantOrderId) {
        var payment = payments.lockByMerchantOrderId(merchantOrderId)
                .orElseThrow(() -> new ParkingApiException(HttpStatus.NOT_FOUND, "order_not_found",
                        "Unknown parking order."));

        if (payment.getStatus() == SessionPaymentStatus.PENDING) {
            PspTransactionStatus pspStatus = pspClient.checkStatus(merchantOrderId);
            apply(payment, pspStatus);
        }

        var session = sessions.findById(payment.getSessionId())
                .orElseThrow(() -> new ParkingApiException(HttpStatus.NOT_FOUND, "session_not_found",
                        "Parking session was not found."));
        var zone = zoneService.requireZone(session.getZoneId());
        var vehicle = vehicles.findById(session.getVehicleId()).orElse(null);
        return new SessionResultResponse(merchantOrderId, payment.getStatus(), session.getStatus(), zone.getCode(),
                zone.getName(), vehicle == null ? null : vehicle.getLicensePlate(), session.getAmount(),
                session.getCurrency(), session.getStartsAt(), session.getEndsAt());
    }

    private void apply(SessionPayment payment, PspTransactionStatus pspStatus) {
        Instant now = Instant.now(clock);
        SessionPaymentStatus resolved = SessionPaymentStatus.valueOf(pspStatus.status());
        payment.applyFinalStatus(resolved, pspStatus.globalTransactionId(), now);
        if (resolved == SessionPaymentStatus.PENDING) {
            return;
        }
        var session = sessions.lockById(payment.getSessionId())
                .orElseThrow(() -> new ParkingApiException(HttpStatus.NOT_FOUND, "session_not_found",
                        "Parking session was not found."));
        if (resolved == SessionPaymentStatus.SUCCEEDED) {
            session.activate(now);
        } else {
            session.markPaymentFailed(now);
        }
    }

    private SessionResponse toResponse(ParkingSession session) {
        var zone = zoneService.requireZone(session.getZoneId());
        var vehicle = vehicles.findById(session.getVehicleId()).orElse(null);
        return new SessionResponse(session.getId(), session.getStatus(), zone.getCode(), zone.getName(),
                vehicle == null ? null : vehicle.getLicensePlate(), session.getAmount(), session.getCurrency(),
                session.getRequestedDurationMinutes(), session.getStartsAt(), session.getEndsAt(),
                session.getCreatedAt());
    }
}
