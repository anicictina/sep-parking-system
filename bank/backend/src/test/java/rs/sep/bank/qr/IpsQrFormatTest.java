package rs.sep.bank.qr;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Expected outcomes mirror the answers of the official NBS validator (https://nbs.rs/QRcode/api/qr/v1/validate)
 * for the same payloads.
 */
class IpsQrFormatTest {

    private static final String ACCOUNT = "999000000000000151";
    private static final String NBS_EXAMPLE =
            "K:PR|V:01|C:1|R:840000000095584510|N:UPRAVA CARINA MF|I:RSD216436,50|SF:189|RO:97163220000111111111000";

    @Test
    void acceptsTheOfficialNbsExample() {
        var result = IpsQrFormat.validate(NBS_EXAMPLE);

        assertThat(result.valid()).isTrue();
        assertThat(result.code().payeeAccount()).isEqualTo("840000000095584510");
        assertThat(result.code().payeeName()).isEqualTo("UPRAVA CARINA MF");
        assertThat(result.code().amount()).isEqualByComparingTo("216436.50");
        assertThat(result.code().paymentCode()).isEqualTo("189");
        assertThat(result.code().reference()).isEqualTo("97163220000111111111000");
    }

    @Test
    void generatesAPayloadWithTagsInTheNbsOrder() {
        String payload = IpsQrFormat.generate(new IpsQrCode(ACCOUNT, "Parking servis doo", new BigDecimal("150.0000"),
                null, "221", "Placanje usluge", "9744123456789012"));

        assertThat(payload).isEqualTo(
                "K:PR|V:01|C:1|R:999000000000000151|N:Parking servis doo|I:RSD150,00|SF:221|S:Placanje usluge"
                        + "|RO:9744123456789012");
        assertThat(IpsQrFormat.validate(payload).valid()).isTrue();
    }

    @Test
    void formatsAmountsWithADecimalCommaAndTwoDecimals() {
        assertThat(IpsQrFormat.formatAmount(new BigDecimal("3596.13"))).isEqualTo("RSD3596,13");
        assertThat(IpsQrFormat.formatAmount(new BigDecimal("150"))).isEqualTo("RSD150,00");
        assertThat(IpsQrFormat.formatAmount(new BigDecimal("150.5000"))).isEqualTo("RSD150,50");
        assertThatThrownBy(() -> IpsQrFormat.formatAmount(new BigDecimal("1.005")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> IpsQrFormat.formatAmount(BigDecimal.ZERO)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void acceptsAmountsWithZeroToTwoDecimalsButRequiresTheComma() {
        assertThat(valid("I:RSD150,5")).isTrue();
        assertThat(valid("I:RSD150,")).isTrue();
        assertThat(valid("I:RSD150")).isFalse();
        assertThat(valid("I:EUR150,00")).isFalse();
        assertThat(valid("I:RSD1234567890123,00")).isFalse();
    }

    @Test
    void rejectsAWrongAccountControlNumber() {
        var result = IpsQrFormat.validate(
                "K:PR|V:01|C:1|R:840000000095584511|N:X|I:RSD1,00|SF:189");
        assertThat(result.valid()).isFalse();
        assertThat(result.errors()).anyMatch(error -> error.startsWith("Tag R"));
    }

    @Test
    void requiresMandatoryTags() {
        var withoutAmount = IpsQrFormat.validate("K:PR|V:01|C:1|R:" + ACCOUNT + "|N:Parking servis doo|SF:221");
        var withoutCode = IpsQrFormat.validate("K:PR|V:01|C:1|R:" + ACCOUNT + "|N:Parking servis doo|I:RSD150,00");

        assertThat(withoutAmount.errors()).contains("Obavezni tag I nije naveden.");
        assertThat(withoutCode.errors()).contains("Obavezni tag SF nije naveden.");
    }

    @Test
    void rejectsUnknownDuplicateAndEmptyTags() {
        assertThat(IpsQrFormat.validate(base() + "|X:abc").valid()).isFalse();
        assertThat(IpsQrFormat.validate(base() + "|SF:221").valid()).isFalse();
        assertThat(IpsQrFormat.validate(base() + "|S:").valid()).isFalse();
    }

    @Test
    void acceptsTagsInAnyOrderLikeTheNbsValidator() {
        assertThat(IpsQrFormat.validate("K:PR|V:01|C:1|R:" + ACCOUNT + "|I:RSD150,00|N:Parking servis doo|SF:221")
                .valid()).isTrue();
    }

    @Test
    void validatesPaymentCode() {
        assertThat(IpsQrFormat.validate("K:PR|V:01|C:1|R:" + ACCOUNT + "|N:Parking|I:RSD150,00|SF:321").valid())
                .isFalse();
        assertThat(IpsQrFormat.validate("K:PR|V:01|C:1|R:" + ACCOUNT + "|N:Parking|I:RSD150,00|SF:22").valid())
                .isFalse();
    }

    @Test
    void validatesTextLengths() {
        assertThat(valid("S:" + "x".repeat(35))).isTrue();
        assertThat(valid("S:" + "x".repeat(36))).isFalse();
        assertThat(IpsQrFormat.validate("K:PR|V:01|C:1|R:" + ACCOUNT + "|N:" + "x".repeat(70) + "|I:RSD1,00|SF:221")
                .valid()).isTrue();
        assertThat(IpsQrFormat.validate("K:PR|V:01|C:1|R:" + ACCOUNT + "|N:" + "x".repeat(71) + "|I:RSD1,00|SF:221")
                .valid()).isFalse();
        assertThat(IpsQrFormat.validate("K:PR|V:01|C:1|R:" + ACCOUNT + "|N:Parking servis doo\r\nBeograd"
                + "|I:RSD1,00|SF:221").valid()).isTrue();
    }

    @Test
    void validatesModel97References() {
        assertThat(valid("RO:97163220000111111111000")).isTrue();
        assertThat(valid("RO:9744123456789012")).isTrue();
        assertThat(valid("RO:97173220000111111111000")).isFalse();
        assertThat(valid("RO:9702123456789012")).isFalse();
        assertThat(valid("RO:97" + "1".repeat(24))).isFalse();
        assertThat(valid("RO:00123-456")).isTrue();
    }

    @Test
    void onlyAcceptsPaymentToPayeeCodes() {
        assertThat(IpsQrFormat.validate(base().replace("K:PR", "K:PT")).valid()).isFalse();
        assertThat(IpsQrFormat.validate(base().replace("V:01", "V:02")).valid()).isFalse();
        assertThat(IpsQrFormat.validate(base().replace("C:1", "C:2")).valid()).isFalse();
    }

    @Test
    void rejectsEmptyInput() {
        assertThat(IpsQrFormat.validate(null).valid()).isFalse();
        assertThat(IpsQrFormat.validate("  ").valid()).isFalse();
        assertThat(IpsQrFormat.validate("nije qr kod").valid()).isFalse();
    }

    @Test
    void neverGeneratesAnInvalidCode() {
        assertThatThrownBy(() -> IpsQrFormat.generate(new IpsQrCode("123", "Parking", BigDecimal.TEN, null, "221",
                null, null))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> IpsQrFormat.generate(new IpsQrCode(ACCOUNT, "Parking", BigDecimal.TEN, null, "221",
                "x".repeat(36), null))).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rendersAPngImage() {
        byte[] png = QrImageRenderer.png(NBS_EXAMPLE, 300);
        assertThat(png).startsWith((byte) 0x89, (byte) 'P', (byte) 'N', (byte) 'G');
    }

    private static String base() {
        return "K:PR|V:01|C:1|R:" + ACCOUNT + "|N:Parking servis doo|I:RSD150,00|SF:221";
    }

    private static boolean valid(String extraOrReplacement) {
        String tag = extraOrReplacement.substring(0, extraOrReplacement.indexOf(':'));
        String payload = "I".equals(tag)
                ? "K:PR|V:01|C:1|R:" + ACCOUNT + "|N:Parking servis doo|" + extraOrReplacement + "|SF:221"
                : base() + "|" + extraOrReplacement;
        return IpsQrFormat.validate(payload).valid();
    }
}
