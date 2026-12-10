package rs.sep.bank.qr;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;
import java.util.regex.Pattern;

/**
 * Generator and validator of NBS IPS QR codes (type "PR"), following the rules of the NBS generator/validator
 * (https://ips.nbs.rs): tags are separated by "|", every tag is "TAG:value", K/V/C/R/N/I/SF are mandatory.
 */
public final class IpsQrFormat {

    public static final String CURRENCY = "RSD";

    private static final List<String> ALLOWED_TAGS = List.of("K", "V", "C", "R", "N", "I", "P", "SF", "S", "RO", "RL");
    private static final List<String> MANDATORY_TAGS = List.of("K", "V", "C", "R", "N", "I", "SF");
    private static final Pattern AMOUNT = Pattern.compile("^RSD([0-9]+),([0-9]{0,2})$");
    private static final Pattern PAYMENT_CODE = Pattern.compile("^[12][0-9]{2}$");
    private static final Pattern MODEL = Pattern.compile("^[0-9]{2}");
    private static final Pattern FREE_REFERENCE = Pattern.compile("^[0-9A-Za-z-]+$");

    private IpsQrFormat() {
    }

    /** Builds the QR payload. The result is validated, so an invalid input never produces a QR code. */
    public static String generate(IpsQrCode code) {
        var payload = new StringJoiner("|");
        payload.add("K:PR").add("V:01").add("C:1");
        payload.add("R:" + code.payeeAccount());
        payload.add("N:" + code.payeeName());
        payload.add("I:" + formatAmount(code.amount()));
        if (hasText(code.payerName())) {
            payload.add("P:" + code.payerName());
        }
        payload.add("SF:" + code.paymentCode());
        if (hasText(code.purpose())) {
            payload.add("S:" + code.purpose());
        }
        if (hasText(code.reference())) {
            payload.add("RO:" + code.reference());
        }
        String result = payload.toString();
        var validation = validate(result);
        if (!validation.valid()) {
            throw new IllegalArgumentException(String.join(" ", validation.errors()));
        }
        return result;
    }

    /** "RSD" followed by the amount with a decimal comma and exactly two decimals, e.g. RSD3596,13. */
    public static String formatAmount(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) {
            throw new IllegalArgumentException("Amount must be positive.");
        }
        BigDecimal scaled;
        try {
            scaled = amount.setScale(2, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException exception) {
            throw new IllegalArgumentException("Amount must have at most two decimals.", exception);
        }
        return CURRENCY + scaled.toPlainString().replace('.', ',');
    }

    public static ValidationResult validate(String payload) {
        if (payload == null || payload.isBlank()) {
            return ValidationResult.invalid(List.of("QR kôd je prazan."));
        }
        List<String> errors = new ArrayList<>();
        Map<String, String> tags = new LinkedHashMap<>();
        for (String element : payload.strip().split("\\|", -1)) {
            int colon = element.indexOf(':');
            if (colon <= 0) {
                errors.add("Element '" + element + "' nije u formatu TAG:vrednost.");
                continue;
            }
            String tag = element.substring(0, colon);
            String value = element.substring(colon + 1);
            if (!ALLOWED_TAGS.contains(tag)) {
                errors.add("Tag " + tag + " nije dozvoljen. Dozvoljeni tagovi: " + ALLOWED_TAGS + ".");
                continue;
            }
            if (tags.containsKey(tag)) {
                errors.add("Tag " + tag + " se pojavljuje više puta.");
                continue;
            }
            if (value.isEmpty()) {
                errors.add("Tag " + tag + " mora imati vrednost.");
            }
            tags.put(tag, value);
        }
        for (String tag : MANDATORY_TAGS) {
            if (!tags.containsKey(tag)) {
                errors.add("Obavezni tag " + tag + " nije naveden.");
            }
        }

        check(tags, "K", "PR"::equals, "Tag K (identifikacioni kôd) mora imati vrednost PR.", errors);
        check(tags, "V", "01"::equals, "Tag V (verzija) mora imati vrednost 01.", errors);
        check(tags, "C", "1"::equals, "Tag C (znakovni skup) mora imati vrednost 1 (UTF-8).", errors);
        check(tags, "R", Mod97::isValidAccountNumber,
                "Tag R - broj računa primaoca mora imati 18 cifara i ispravan kontrolni broj (model 97).", errors);
        check(tags, "N", value -> value.length() <= 70 && value.split("\r?\n", -1).length <= 3,
                "Tag N - naziv primaoca može imati najviše 70 karaktera u najviše 3 reda.", errors);
        check(tags, "I", value -> value.length() >= 5 && value.length() <= 18 && AMOUNT.matcher(value).matches(),
                "Tag I - iznos mora biti u formatu RSD<iznos>,<decimale> (5 do 18 karaktera), npr. RSD150,00.", errors);
        check(tags, "P", value -> value.length() <= 70 && value.split("\r?\n", -1).length <= 3,
                "Tag P - naziv platioca može imati najviše 70 karaktera u najviše 3 reda.", errors);
        check(tags, "SF", value -> PAYMENT_CODE.matcher(value).matches(),
                "Tag SF - šifra plaćanja mora imati tri cifre, a prva mora biti 1 ili 2.", errors);
        check(tags, "S", value -> value.length() <= 35,
                "Tag S - svrha plaćanja može imati najviše 35 karaktera.", errors);
        check(tags, "RO", IpsQrFormat::isValidReference,
                "Tag RO - poziv na broj mora imati najviše 25 karaktera, počinjati modelom (2 cifre), "
                        + "a za model 97 imati ispravan kontrolni broj.", errors);
        check(tags, "RL", value -> value.length() <= 140,
                "Tag RL - referenca platioca može imati najviše 140 karaktera.", errors);

        if (!errors.isEmpty()) {
            return ValidationResult.invalid(errors);
        }
        var code = new IpsQrCode(tags.get("R"), tags.get("N"), parseAmount(tags.get("I")), tags.get("P"),
                tags.get("SF"), tags.get("S"), tags.get("RO"));
        return new ValidationResult(true, code, List.of());
    }

    private static boolean isValidReference(String value) {
        if (value.length() > 25 || value.length() < 3 || !MODEL.matcher(value).find()) {
            return false;
        }
        String model = value.substring(0, 2);
        String reference = value.substring(2);
        if ("97".equals(model)) {
            return Mod97.isValidModel97Reference(reference);
        }
        return FREE_REFERENCE.matcher(reference).matches();
    }

    private static BigDecimal parseAmount(String value) {
        var matcher = AMOUNT.matcher(value);
        if (!matcher.matches()) {
            throw new IllegalStateException("Amount was validated before parsing.");
        }
        String decimals = matcher.group(2).isEmpty() ? "0" : matcher.group(2);
        return new BigDecimal(matcher.group(1) + "." + decimals).setScale(2, RoundingMode.UNNECESSARY);
    }

    private static void check(Map<String, String> tags, String tag, java.util.function.Predicate<String> rule,
                              String message, List<String> errors) {
        String value = tags.get(tag);
        if (value != null && !value.isEmpty() && !rule.test(value)) {
            errors.add(message);
        }
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    public record ValidationResult(boolean valid, IpsQrCode code, List<String> errors) {

        static ValidationResult invalid(List<String> errors) {
            return new ValidationResult(false, null, List.copyOf(errors));
        }
    }
}
