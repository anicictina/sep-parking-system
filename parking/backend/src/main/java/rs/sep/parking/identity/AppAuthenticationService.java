package rs.sep.parking.identity;

import java.util.Locale;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rs.sep.parking.identity.AuthDtos.LoginRequest;
import rs.sep.parking.identity.AuthDtos.RegisterRequest;
import rs.sep.parking.identity.AuthDtos.TokenResponse;
import rs.sep.parking.identity.AuthDtos.UserResponse;
import rs.sep.parking.web.ParkingApiException;

@Service
class AppAuthenticationService {

    private final AppUserRepository users;
    private final PasswordEncoder passwords;
    private final ParkingJwtService jwt;
    private final String dummyPasswordHash;

    AppAuthenticationService(AppUserRepository users, PasswordEncoder passwords, ParkingJwtService jwt) {
        this.users = users;
        this.passwords = passwords;
        this.jwt = jwt;
        this.dummyPasswordHash = passwords.encode(UUID.randomUUID().toString());
    }

    TokenResponse register(RegisterRequest request) {
        String email = request.email().strip().toLowerCase(Locale.ROOT);
        if (!PasswordPolicy.isValidNewPassword(request.password())) {
            throw new ParkingApiException(HttpStatus.BAD_REQUEST, "invalid_password",
                    "Password must have at least " + PasswordPolicy.MIN_LENGTH + " characters and at most "
                            + PasswordPolicy.MAX_UTF8_BYTES + " UTF-8 bytes.");
        }
        if (users.existsByEmail(email)) {
            throw new ParkingApiException(HttpStatus.CONFLICT, "email_in_use", "Email is already in use.");
        }
        var user = users.save(AppUser.register(email, passwords.encode(request.password())));
        return jwt.issue(user);
    }

    TokenResponse login(LoginRequest request) {
        var user = users.findByEmail(request.email().strip().toLowerCase(Locale.ROOT)).orElse(null);
        boolean matches = PasswordPolicy.fitsBcrypt(request.password())
                && passwords.matches(request.password(), user == null ? dummyPasswordHash : user.getPasswordHash());

        if (!matches || user == null || user.getStatus() != AppUserStatus.ACTIVE) {
            throw new ParkingApiException(HttpStatus.UNAUTHORIZED, "invalid_credentials", "Email or password is invalid.");
        }
        return jwt.issue(user);
    }

    @Transactional
    UserResponse updateNotifyPreference(UUID userId, int minutes) {
        var user = users.findById(userId)
                .orElseThrow(() -> new ParkingApiException(HttpStatus.UNAUTHORIZED, "invalid_token", "Account not found."));
        user.changeNotifyMinutesBeforeExpiry(minutes);
        return UserResponse.from(user);
    }
}
