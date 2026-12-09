package rs.sep.bank.ledger;

import java.time.YearMonth;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CardValidationTest {

    @Test
    void acceptsAKnownLuhnValidVisaPan() {
        assertThat(CardValidation.validatePan("4111111111111111")).contains(CardBrand.VISA);
        assertThat(CardValidation.validatePan("4111 1111 1111 1111")).contains(CardBrand.VISA);
    }

    @Test
    void rejectsAPanThatFailsTheLuhnChecksum() {
        assertThat(CardValidation.validatePan("4111111111111112")).isEmpty();
    }

    @Test
    void rejectsNonNumericOrWrongLengthInput() {
        assertThat(CardValidation.validatePan("411111111111111a")).isEmpty();
        assertThat(CardValidation.validatePan("41111111")).isEmpty();
        assertThat(CardValidation.validatePan(null)).isEmpty();
    }

    @Test
    void detectsMastercardAndAmex() {
        assertThat(CardValidation.validatePan("5500000000000004")).contains(CardBrand.MASTERCARD);
        assertThat(CardValidation.validatePan("340000000000009")).contains(CardBrand.AMEX);
    }

    @Test
    void parsesAWellFormedFutureExpiry() {
        var now = YearMonth.of(2026, 12);
        assertThat(CardValidation.validateExpiry("01/27", now)).contains(YearMonth.of(2027, 1));
        assertThat(CardValidation.validateExpiry("12/26", now)).contains(YearMonth.of(2026, 12));
    }

    @Test
    void rejectsAnExpiredOrMalformedDate() {
        var now = YearMonth.of(2026, 12);
        assertThat(CardValidation.validateExpiry("11/26", now)).isEmpty();
        assertThat(CardValidation.validateExpiry("13/27", now)).isEmpty();
        assertThat(CardValidation.validateExpiry("1/27", now)).isEmpty();
        assertThat(CardValidation.validateExpiry(null, now)).isEmpty();
    }

    @Test
    void validatesSecurityCodeLengthPerBrand() {
        assertThat(CardValidation.validateSecurityCode("123", CardBrand.VISA)).isTrue();
        assertThat(CardValidation.validateSecurityCode("1234", CardBrand.VISA)).isFalse();
        assertThat(CardValidation.validateSecurityCode("1234", CardBrand.AMEX)).isTrue();
        assertThat(CardValidation.validateSecurityCode("123", CardBrand.AMEX)).isFalse();
        assertThat(CardValidation.validateSecurityCode("12a", CardBrand.VISA)).isFalse();
    }

    @Test
    void validatesHolderNameShapeAndLength() {
        assertThat(CardValidation.validateHolderName("Marko Markovic")).isTrue();
        assertThat(CardValidation.validateHolderName("O'Brien-Smith")).isTrue();
        assertThat(CardValidation.validateHolderName("")).isFalse();
        assertThat(CardValidation.validateHolderName("A")).isFalse();
        assertThat(CardValidation.validateHolderName("Marko123")).isFalse();
        assertThat(CardValidation.validateHolderName("x".repeat(27))).isFalse();
    }

    @Test
    void masksAllButTheLastFourDigits() {
        assertThat(CardValidation.maskPan("4111111111111111")).endsWith("1111");
        assertThat(CardValidation.maskPan("4111111111111111")).doesNotContain("41111111111111");
    }
}
