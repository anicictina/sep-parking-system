package rs.sep.parking.identity;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import rs.sep.parking.identity.AuthDtos.LoginRequest;
import rs.sep.parking.identity.AuthDtos.RegisterRequest;
import rs.sep.parking.identity.AuthDtos.TokenResponse;
import rs.sep.parking.identity.AuthDtos.UpdateNotifyPreferenceRequest;
import rs.sep.parking.identity.AuthDtos.UserResponse;
import rs.sep.parking.web.ParkingApiException;

/** Spec: "registraciju i prijavu u aplikaciji kako bi mogli koristiti usluge sistema" — za razliku od PSP-a
 * (gde samo super admin registruje klijente), krajnji korisnik parking sistema se sam registruje. */
@RestController
@RequestMapping("/api/auth")
class AuthController {

    private final AppAuthenticationService authentication;
    private final AppUserRepository users;

    AuthController(AppAuthenticationService authentication, AppUserRepository users) {
        this.authentication = authentication;
        this.users = users;
    }

    @PostMapping("/register")
    ResponseEntity<TokenResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authentication.register(request));
    }

    @PostMapping("/login")
    TokenResponse login(@Valid @RequestBody LoginRequest request) {
        return authentication.login(request);
    }

    @GetMapping("/me")
    UserResponse me(@AuthenticationPrincipal AppUserPrincipal principal) {
        var user = users.findById(principal.id())
                .orElseThrow(() -> new ParkingApiException(HttpStatus.UNAUTHORIZED, "invalid_token", "Account not found."));
        return UserResponse.from(user);
    }

    @PutMapping("/notify-preference")
    UserResponse updateNotifyPreference(@AuthenticationPrincipal AppUserPrincipal principal,
                                        @Valid @RequestBody UpdateNotifyPreferenceRequest request) {
        return authentication.updateNotifyPreference(principal.id(), request.notifyMinutesBeforeExpiry());
    }
}
