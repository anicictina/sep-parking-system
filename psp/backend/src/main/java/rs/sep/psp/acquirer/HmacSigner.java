package rs.sep.psp.acquirer;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/** HMAC-SHA256 signing used to authenticate requests between the PSP and the acquiring bank. */
final class HmacSigner {

    private HmacSigner() {
    }

    static String sign(String base64Secret, String payload) {
        byte[] secret = Base64.getDecoder().decode(base64Secret);
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("HMAC-SHA256 is unavailable.", exception);
        }
    }

    static boolean matches(String base64Secret, String payload, String providedSignatureHex) {
        if (providedSignatureHex == null || providedSignatureHex.isBlank()) {
            return false;
        }
        String expected = sign(base64Secret, payload);
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.US_ASCII),
                providedSignatureHex.getBytes(StandardCharsets.US_ASCII));
    }

    static void requireValidSecret(String base64Secret, String property) {
        byte[] decoded;
        try {
            decoded = Base64.getDecoder().decode(base64Secret);
        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException(property + " must contain a Base64 key");
        }
        if (decoded.length < 32) {
            throw new IllegalStateException(property + " must encode at least 32 random bytes");
        }
    }
}
