package rs.sep.parking.identity;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PasswordPolicyTest {

    @Test
    void acceptsAPasswordAtTheMinimumLength() {
        assertThat(PasswordPolicy.isValidNewPassword("a".repeat(PasswordPolicy.MIN_LENGTH))).isTrue();
    }

    @Test
    void rejectsAPasswordBelowTheMinimumLength() {
        assertThat(PasswordPolicy.isValidNewPassword("a".repeat(PasswordPolicy.MIN_LENGTH - 1))).isFalse();
    }

    @Test
    void rejectsBlankPasswords() {
        assertThat(PasswordPolicy.isValidNewPassword("   ")).isFalse();
    }

    @Test
    void rejectsPasswordsThatExceedTheBcryptByteLimit() {
        // 73 multi-byte characters (3 UTF-8 bytes each) exceed the 72-byte bcrypt input limit.
        String tooLong = "€".repeat(25);
        assertThat(PasswordPolicy.fitsBcrypt(tooLong)).isFalse();
        assertThat(PasswordPolicy.isValidNewPassword(tooLong)).isFalse();
    }
}
