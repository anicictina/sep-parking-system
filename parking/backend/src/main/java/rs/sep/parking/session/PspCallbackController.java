package rs.sep.parking.session;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** Spec. korak 6 (iz ugla klijenta): PSP "koristi API parking sistema kako bi se kupac prebacio na stranicu koja
 * prikazuje status". Ovo je nas callbackUrl, konfigurisan na PSP integraciji (vidi .env PARKING_PSP_*). */
@RestController
class PspCallbackController {

    private final SessionService sessions;

    PspCallbackController(SessionService sessions) {
        this.sessions = sessions;
    }

    @PostMapping("/api/psp/callback")
    ResponseEntity<Void> callback(@RequestBody PspCallbackPayload payload) {
        sessions.reconcileAndGet(payload.merchantOrderId());
        return ResponseEntity.ok().build();
    }
}
