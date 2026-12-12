package rs.sep.parking.identity;

import java.nio.charset.StandardCharsets;

/** Minimum length follows PCI DSS v4.0.1 req. 8.3.6 baseline (>= 12 characters). */
final class PasswordPolicy {

    static final int MIN_LENGTH = 12;
    static final int MAX_UTF8_BYTES = 72;

    private PasswordPolicy() {
    }

    static boolean fitsBcrypt(String password) {
        return password.getBytes(StandardCharsets.UTF_8).length <= MAX_UTF8_BYTES;
    }

    static boolean isValidNewPassword(String password) {
        return !password.isBlank() && password.codePointCount(0, password.length()) >= MIN_LENGTH && fitsBcrypt(password);
    }
}
