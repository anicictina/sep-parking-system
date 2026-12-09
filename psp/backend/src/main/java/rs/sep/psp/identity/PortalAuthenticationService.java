package rs.sep.psp.identity;

import java.util.Locale;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rs.sep.psp.audit.AuditEventType;
import rs.sep.psp.audit.AuditOutcome;
import rs.sep.psp.audit.PortalAuditService;
import rs.sep.psp.identity.AuthDtos.ChangePasswordRequest;
import rs.sep.psp.identity.AuthDtos.LoginRequest;
import rs.sep.psp.identity.AuthDtos.TokenResponse;
import rs.sep.psp.web.PortalApiException;

@Service
class PortalAuthenticationService {

    private final PortalUserRepository users;
    private final PasswordEncoder passwords;
    private final PortalJwtService jwt;
    private final PortalAuditService audit;
    private final String dummyPasswordHash;

    PortalAuthenticationService(PortalUserRepository users, PasswordEncoder passwords, PortalJwtService jwt,
                                PortalAuditService audit) {
        this.users = users;
        this.passwords = passwords;
        this.jwt = jwt;
        this.audit = audit;
        this.dummyPasswordHash = passwords.encode(UUID.randomUUID().toString());
    }

    TokenResponse login(LoginRequest request) {
        var user = users.findByEmail(request.email().strip().toLowerCase(Locale.ROOT)).orElse(null);
        var principal = user == null ? null : PortalPrincipal.from(user);
        boolean matches = PasswordPolicy.fitsBcrypt(request.password())
                && passwords.matches(request.password(), user == null ? dummyPasswordHash : user.getPasswordHash());

        if (!matches || user == null || user.getStatus() != PortalUserStatus.ACTIVE) {
            audit.record(AuditEventType.LOGIN, AuditOutcome.FAILURE,
                    principal == null ? null : principal.id(), principal == null ? null : principal.merchantId());
            throw new PortalApiException(HttpStatus.UNAUTHORIZED, "invalid_credentials", "Email or password is invalid.");
        }

        var response = jwt.issue(principal);
        audit.record(AuditEventType.LOGIN, AuditOutcome.SUCCESS, principal.id(), principal.merchantId());
        return response;
    }

    @Transactional
    public TokenResponse changeTemporaryPassword(PortalPrincipal principal, ChangePasswordRequest request) {
        var user = users.lockById(principal.id())
                .filter(account -> account.getStatus() == PortalUserStatus.ACTIVE)
                .filter(PortalUser::isPasswordChangeRequired)
                .filter(account -> account.getCredentialVersion() == principal.credentialVersion())
                .orElseThrow(() -> new PortalApiException(HttpStatus.UNAUTHORIZED, "invalid_token",
                        "An active password-change token is required."));

        if (!PasswordPolicy.fitsBcrypt(request.currentPassword())
                || !passwords.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new PortalApiException(HttpStatus.BAD_REQUEST, "invalid_current_password", "Current password is invalid.");
        }
        if (!PasswordPolicy.isValidNewPassword(request.newPassword())
                || passwords.matches(request.newPassword(), user.getPasswordHash())) {
            throw new PortalApiException(HttpStatus.BAD_REQUEST, "invalid_new_password",
                    "Use a different password with at least 15 characters and at most 72 UTF-8 bytes.");
        }

        user.changePasswordHash(passwords.encode(request.newPassword()));
        audit.record(AuditEventType.PASSWORD_CHANGE, AuditOutcome.SUCCESS, principal.id(), principal.merchantId());
        return jwt.issue(PortalPrincipal.from(user));
    }
}
