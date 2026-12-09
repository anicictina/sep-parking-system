package rs.sep.psp.identity;

import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import rs.sep.psp.identity.AuthDtos.ChangePasswordRequest;
import rs.sep.psp.identity.AuthDtos.LoginRequest;
import rs.sep.psp.identity.AuthDtos.TokenResponse;
import rs.sep.psp.identity.AuthDtos.UserResponse;

@RestController
@RequestMapping("/api/auth")
class AuthController {

    private final PortalAuthenticationService authentication;

    AuthController(PortalAuthenticationService authentication) {
        this.authentication = authentication;
    }

    @PostMapping("/login")
    TokenResponse login(@Valid @RequestBody LoginRequest request) {
        return authentication.login(request);
    }

    @GetMapping("/me")
    UserResponse me(@AuthenticationPrincipal PortalPrincipal principal) {
        return UserResponse.from(principal);
    }

    @PostMapping("/change-password")
    TokenResponse changePassword(@AuthenticationPrincipal PortalPrincipal principal,
                                 @Valid @RequestBody ChangePasswordRequest request) {
        return authentication.changeTemporaryPassword(principal, request);
    }
}
