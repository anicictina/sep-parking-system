package rs.sep.bank.qr;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class Mod97Test {

    @Test
    void validatesKnownAccountNumbers() {
        assertThat(Mod97.isValidAccountNumber("840000000095584510")).isTrue();
        assertThat(Mod97.isValidAccountNumber("840000000095584511")).isFalse();
        assertThat(Mod97.isValidAccountNumber("84000000009558451")).isFalse();
        assertThat(Mod97.isValidAccountNumber("84000000009558451a")).isFalse();
        assertThat(Mod97.isValidAccountNumber(null)).isFalse();
    }

    @Test
    void buildsAccountNumbersWithControlDigits() {
        assertThat(Mod97.accountNumber("999", 1)).isEqualTo("999000000000000151");
        assertThat(Mod97.accountNumber("840", 955845)).isEqualTo("840000000095584510");
        for (long account = 0; account < 500; account++) {
            assertThat(Mod97.isValidAccountNumber(Mod97.accountNumber("265", account))).isTrue();
        }
    }

    @Test
    void computesModel97References() {
        assertThat(Mod97.model97Reference("3220000111111111000")).isEqualTo("163220000111111111000");
        assertThat(Mod97.model97Reference("123456789012")).isEqualTo("44123456789012");
        assertThat(Mod97.isValidModel97Reference("44123456789012")).isTrue();
        assertThat(Mod97.isValidModel97Reference("02123456789012")).isFalse();
    }

    @Test
    void formatsAccountNumbersForDisplay() {
        assertThat(Mod97.format("999000000000000151")).isEqualTo("999-0000000000001-51");
    }
}
