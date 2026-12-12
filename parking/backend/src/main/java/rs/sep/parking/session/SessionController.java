package rs.sep.parking.session;

import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import rs.sep.parking.identity.AppUserPrincipal;
import rs.sep.parking.session.SessionDtos.SessionResponse;
import rs.sep.parking.session.SessionDtos.SessionResultResponse;
import rs.sep.parking.session.SessionDtos.StartSessionRequest;
import rs.sep.parking.session.SessionDtos.StartSessionResponse;

/** Spec: pokretanje parking sesije, pregled aktivnih sesija i istorije (autentifikovano), plus dve javne rute
 * koje ne zahtevaju JWT jer ih ne poziva ulogovani korisnikov browser direktno vec PSP (callback) ili rezultat
 * stranica posle redirecta sa PSP-a/banke, gde se korisnikov token (u memoriji SPA-a) gubi usled navigacije. */
@RestController
@RequestMapping("/api/sessions")
class SessionController {

    private final SessionService sessions;

    SessionController(SessionService sessions) {
        this.sessions = sessions;
    }

    @PostMapping
    ResponseEntity<StartSessionResponse> start(@AuthenticationPrincipal AppUserPrincipal principal,
                                               @Valid @RequestBody StartSessionRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(sessions.start(principal.id(), request));
    }

    @GetMapping("/active")
    List<SessionResponse> active(@AuthenticationPrincipal AppUserPrincipal principal) {
        return sessions.listActive(principal.id());
    }

    @GetMapping("/history")
    List<SessionResponse> history(@AuthenticationPrincipal AppUserPrincipal principal) {
        return sessions.listHistory(principal.id());
    }

    @GetMapping("/by-order/{merchantOrderId}")
    SessionResultResponse byOrder(@PathVariable String merchantOrderId) {
        return sessions.reconcileAndGet(merchantOrderId);
    }

    @GetMapping("/{sessionId}")
    SessionResponse get(@AuthenticationPrincipal AppUserPrincipal principal, @PathVariable UUID sessionId) {
        return sessions.get(principal.id(), sessionId);
    }
}
