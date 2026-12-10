package rs.sep.bank.mobile;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Locale;
import org.hibernate.Hibernate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rs.sep.bank.ledger.Hashes;
import rs.sep.bank.web.BankApiException;

/** Sign-in for the mobile banking app: opaque random bearer tokens with a fixed lifetime. */
@Service
class MobileAuthService {

    private static final String BEARER = "Bearer ";

    private final BankUserRepository users;
    private final MobileSessionRepository sessions;
    private final PasswordEncoder passwords;
    private final Duration sessionTtl;
    private final SecureRandom random = new SecureRandom();
    private final String dummyHash;

    MobileAuthService(BankUserRepository users, MobileSessionRepository sessions, PasswordEncoder passwords,
                      @Value("${bank.mobile.session-ttl}") Duration sessionTtl) {
        this.users = users;
        this.sessions = sessions;
        this.passwords = passwords;
        this.sessionTtl = sessionTtl;
        this.dummyHash = passwords.encode("timing-equalizer-" + random.nextLong());
    }

    @Transactional
    IssuedSession login(String username, String password) {
        var user = username == null ? null : users.findByUsername(username.trim().toLowerCase(Locale.ROOT)).orElse(null);
        // Always run one BCrypt comparison so an unknown username takes as long as a wrong password.
        boolean matches = passwords.matches(password == null ? "" : password,
                user == null ? dummyHash : user.getPasswordHash());
        if (user == null || !matches) {
            throw new BankApiException(HttpStatus.UNAUTHORIZED, "invalid_credentials",
                    "Pogrešno korisničko ime ili lozinka.");
        }
        sessions.deleteExpired(Instant.now());

        byte[] tokenBytes = new byte[32];
        random.nextBytes(tokenBytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(tokenBytes);
        Instant expiresAt = Instant.now().plus(sessionTtl);
        sessions.save(new MobileSession(Hashes.sha256Hex(token), user, expiresAt));
        return new IssuedSession(token, expiresAt, user);
    }

    @Transactional(readOnly = true)
    BankUser authenticate(String authorization) {
        String token = extractToken(authorization);
        var session = sessions.findByTokenHash(Hashes.sha256Hex(token)).orElseThrow(MobileAuthService::unauthenticated);
        if (session.isExpired(Instant.now())) {
            throw unauthenticated();
        }
        var user = session.getUser();
        Hibernate.initialize(user.getAccount()); // read outside this transaction by the controller
        return user;
    }

    @Transactional
    void logout(String authorization) {
        sessions.deleteByTokenHash(Hashes.sha256Hex(extractToken(authorization)));
    }

    private static String extractToken(String authorization) {
        if (authorization == null || !authorization.startsWith(BEARER) || authorization.length() <= BEARER.length()) {
            throw unauthenticated();
        }
        return authorization.substring(BEARER.length()).trim();
    }

    private static BankApiException unauthenticated() {
        return new BankApiException(HttpStatus.UNAUTHORIZED, "unauthenticated", "Prijavite se ponovo.");
    }

    record IssuedSession(String token, Instant expiresAt, BankUser user) {
    }
}
