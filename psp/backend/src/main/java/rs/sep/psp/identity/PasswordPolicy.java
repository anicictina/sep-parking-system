package rs.sep.psp.identity;

import java.nio.charset.StandardCharsets;

final class PasswordPolicy {

    private PasswordPolicy() {
    }

    static boolean fitsBcrypt(String password) {
        return password.getBytes(StandardCharsets.UTF_8).length <= 72;
    }

    static boolean isValidNewPassword(String password) {
        return !password.isBlank() && password.codePointCount(0, password.length()) >= 15 && fitsBcrypt(password);
    }
}
