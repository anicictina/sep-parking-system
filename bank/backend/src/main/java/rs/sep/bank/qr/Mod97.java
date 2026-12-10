package rs.sep.bank.qr;

import java.util.regex.Pattern;

/**
 * ISO 7064 MOD 97-10 control digits, as used by Serbian account numbers (18 digits: 3-digit bank code,
 * 13-digit account, 2 control digits) and by the "model 97" payment reference (poziv na broj).
 */
public final class Mod97 {

    private static final Pattern DIGITS = Pattern.compile("^[0-9]+$");
    private static final Pattern ACCOUNT = Pattern.compile("^[0-9]{18}$");

    private Mod97() {
    }

    /** Two control digits for {@code digits}: {@code 98 - (digits * 100 mod 97)}. */
    public static String controlDigits(String digits) {
        requireDigits(digits);
        int remainder = remainder(digits + "00");
        return String.format("%02d", 98 - remainder);
    }

    public static boolean isValidAccountNumber(String accountNumber) {
        return accountNumber != null && ACCOUNT.matcher(accountNumber).matches()
                && controlDigits(accountNumber.substring(0, 16)).equals(accountNumber.substring(16));
    }

    /** Builds an 18-digit account number from a 3-digit bank code and an account sequence number. */
    public static String accountNumber(String bankCode, long account) {
        if (bankCode == null || !bankCode.matches("^[0-9]{3}$")) {
            throw new IllegalArgumentException("Bank code must have exactly 3 digits.");
        }
        if (account < 0 || account > 9_999_999_999_999L) {
            throw new IllegalArgumentException("Account part must fit into 13 digits.");
        }
        String base = bankCode + String.format("%013d", account);
        return base + controlDigits(base);
    }

    /** Reference without the model prefix: control digits followed by {@code digits}. */
    public static String model97Reference(String digits) {
        return controlDigits(digits) + digits;
    }

    /** Validates a model 97 reference (without the leading "97" model code). */
    public static boolean isValidModel97Reference(String reference) {
        return reference != null && reference.length() >= 3 && DIGITS.matcher(reference).matches()
                && controlDigits(reference.substring(2)).equals(reference.substring(0, 2));
    }

    /** Formats an 18-digit account number the way it is printed on payment slips: 999-0000000000001-51. */
    public static String format(String accountNumber) {
        if (accountNumber == null || accountNumber.length() != 18) {
            return accountNumber;
        }
        return accountNumber.substring(0, 3) + '-' + accountNumber.substring(3, 16) + '-' + accountNumber.substring(16);
    }

    private static int remainder(String digits) {
        int remainder = 0;
        for (int i = 0; i < digits.length(); i++) {
            remainder = (remainder * 10 + (digits.charAt(i) - '0')) % 97;
        }
        return remainder;
    }

    private static void requireDigits(String digits) {
        if (digits == null || !DIGITS.matcher(digits).matches()) {
            throw new IllegalArgumentException("Only digits are allowed.");
        }
    }
}
