package rs.sep.bank.ledger;

import java.time.YearMonth;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Pure, side-effect-free validators for the card payment form (spec. "1. Plaćanje platnom karticom", korak 4).
 * Kept framework-free so the rules themselves are directly unit-testable.
 */
public final class CardValidation {

    private static final Pattern DIGITS_ONLY = Pattern.compile("^[0-9]{12,19}$");
    private static final Pattern EXPIRY = Pattern.compile("^(0[1-9]|1[0-2])/([0-9]{2})$");
    private static final Pattern HOLDER_NAME = Pattern.compile("^[A-Za-z]+(?:[ '-][A-Za-z]+){0,4}$");

    private CardValidation() {
    }

    /** Detects the card brand from its PAN and checks the PAN against the Luhn checksum. */
    public static Optional<CardBrand> validatePan(String pan) {
        if (pan == null) {
            return Optional.empty();
        }
        String digits = pan.replace(" ", "");
        if (!DIGITS_ONLY.matcher(digits).matches() || !passesLuhn(digits)) {
            return Optional.empty();
        }
        return detectBrand(digits);
    }

    private static boolean passesLuhn(String digits) {
        int sum = 0;
        boolean doubleDigit = false;
        for (int i = digits.length() - 1; i >= 0; i--) {
            int digit = digits.charAt(i) - '0';
            if (doubleDigit) {
                digit *= 2;
                if (digit > 9) {
                    digit -= 9;
                }
            }
            sum += digit;
            doubleDigit = !doubleDigit;
        }
        return sum % 10 == 0;
    }

    private static Optional<CardBrand> detectBrand(String digits) {
        int length = digits.length();
        if (length == 16 && digits.startsWith("4")) {
            return Optional.of(CardBrand.VISA);
        }
        if (length == 13 && digits.startsWith("4")) {
            return Optional.of(CardBrand.VISA);
        }
        if (length == 16 && matchesRange(digits, 51, 55)) {
            return Optional.of(CardBrand.MASTERCARD);
        }
        if (length == 16 && matchesRange(digits.substring(0, 4), 2221, 2720)) {
            return Optional.of(CardBrand.MASTERCARD);
        }
        if (length == 15 && (digits.startsWith("34") || digits.startsWith("37"))) {
            return Optional.of(CardBrand.AMEX);
        }
        if (length == 16 && digits.startsWith("9891")) {
            return Optional.of(CardBrand.DINA);
        }
        return Optional.empty();
    }

    private static boolean matchesRange(String digits, int lowPrefix, int highPrefix) {
        int prefixLength = Integer.toString(lowPrefix).length();
        int prefix = Integer.parseInt(digits.substring(0, prefixLength));
        return prefix >= lowPrefix && prefix <= highPrefix;
    }

    /** Parses and validates an MM/YY expiry string, rejecting an invalid format or a date already in the past. */
    public static Optional<YearMonth> validateExpiry(String value, YearMonth now) {
        if (value == null) {
            return Optional.empty();
        }
        var matcher = EXPIRY.matcher(value.strip());
        if (!matcher.matches()) {
            return Optional.empty();
        }
        var expiry = YearMonth.of(2000 + Integer.parseInt(matcher.group(2)), Integer.parseInt(matcher.group(1)));
        return expiry.isBefore(now) ? Optional.empty() : Optional.of(expiry);
    }

    public static boolean validateSecurityCode(String code, CardBrand brand) {
        if (code == null) {
            return false;
        }
        int expectedLength = brand == CardBrand.AMEX ? 4 : 3;
        return code.matches("^[0-9]{" + expectedLength + "}$");
    }

    public static boolean validateHolderName(String name) {
        if (name == null) {
            return false;
        }
        String trimmed = name.strip();
        return trimmed.length() >= 2 && trimmed.length() <= 26 && HOLDER_NAME.matcher(trimmed).matches();
    }

    public static String maskPan(String pan) {
        String digits = pan.replace(" ", "");
        return "**** ".repeat(Math.max(0, digits.length() / 4 - 1)) + digits.substring(Math.max(0, digits.length() - 4));
    }
}
