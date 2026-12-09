package rs.sep.psp.identity;

import jakarta.validation.Validator;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
class SuperAdminBootstrap implements ApplicationRunner {

    private final PortalUserRepository users;
    private final PasswordEncoder passwords;
    private final JdbcTemplate database;
    private final Validator validator;
    private final String email;
    private final String password;

    SuperAdminBootstrap(PortalUserRepository users, PasswordEncoder passwords, JdbcTemplate database, Validator validator,
                        @Value("${psp.bootstrap.email}") String email, @Value("${psp.bootstrap.password}") String password) {
        this.users = users;
        this.passwords = passwords;
        this.database = database;
        this.validator = validator;
        this.email = email.strip().toLowerCase(Locale.ROOT);
        this.password = password;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (email.isEmpty() && password.isEmpty()) {
            return;
        }
        database.execute("SELECT pg_advisory_xact_lock(hashtextextended('psp.super-admin-bootstrap', 0))");
        if (users.existsByRole(PortalRole.SUPER_ADMIN)) {
            return;
        }
        if (!validator.validate(new AuthDtos.LoginRequest(email, password)).isEmpty()
                || !PasswordPolicy.isValidNewPassword(password)) {
            throw new IllegalStateException("Configure a valid bootstrap email and a password of 15 characters to 72 UTF-8 bytes");
        }
        if (users.existsByEmail(email)) {
            throw new IllegalStateException("Bootstrap administrator email is already in use");
        }
        users.save(PortalUser.createSuperAdmin(email, passwords.encode(password)));
    }
}
