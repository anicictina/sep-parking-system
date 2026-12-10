package rs.sep.psp.acquirer;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import rs.sep.psp.web.PortalApiException;
import tools.jackson.databind.ObjectMapper;

/** PSP's outbound client toward the Acquirer bank (spec. "Plaćanje platnom karticom", korak 2). */
@Component
public class AcquirerClient {

    private final HttpClient http = HttpClient.newHttpClient();
    private final ObjectMapper json;
    private final URI baseUri;
    private final String merchantId;
    private final String hmacSecret;

    AcquirerClient(ObjectMapper json, @Value("${psp.acquirer.base-url}") String baseUrl,
                   @Value("${psp.acquirer.merchant-id}") String merchantId,
                   @Value("${psp.acquirer.hmac-secret}") String hmacSecret) {
        if (baseUrl.isBlank()) {
            throw new IllegalStateException("Configure PSP_ACQUIRER_BASE_URL");
        }
        if (merchantId.isBlank()) {
            throw new IllegalStateException("Configure PSP_ACQUIRER_MERCHANT_ID");
        }
        HmacSigner.requireValidSecret(hmacSecret, "PSP_ACQUIRER_HMAC_SECRET");
        this.json = json;
        this.baseUri = URI.create(baseUrl);
        this.merchantId = merchantId;
        this.hmacSecret = hmacSecret;
    }

    public AcquirerPaymentResult initializePayment(String stan, Instant pspTimestamp, BigDecimal amount, String currency) {
        return initialize("/api/psp/payments", stan, pspTimestamp, amount, currency);
    }

    /** Spec. "2. Plaćanje QR kodom": same table-2 request; the bank's PAYMENT_URL shows an NBS IPS QR code. */
    public AcquirerPaymentResult initializeQrPayment(String stan, Instant pspTimestamp, BigDecimal amount,
                                                     String currency) {
        return initialize("/api/psp/qr-payments", stan, pspTimestamp, amount, currency);
    }

    /**
     * Spec. tabela 2: "MERCHANT_ID + STAN + PSP_TIMESTAMP može da se koristi kako bi se ispratio status
     * transakcije u slučaju da PSP ne primi odgovor od banke".
     */
    public AcquirerPaymentStatus queryStatus(String stan, Instant pspTimestamp) {
        String timestamp = pspTimestamp.toString();
        String signature = HmacSigner.sign(hmacSecret, merchantId + '|' + stan + '|' + timestamp);
        String query = "?merchantId=" + encode(merchantId) + "&pspTimestamp=" + encode(timestamp);
        var request = HttpRequest.newBuilder(baseUri.resolve("/api/psp/payments/" + encode(stan) + query))
                .header("X-Psp-Signature", signature)
                .timeout(Duration.ofSeconds(10))
                .GET()
                .build();
        var response = send(request);
        if (response.statusCode() / 100 != 2) {
            throw unavailable();
        }
        try {
            return json.readValue(response.body(), AcquirerPaymentStatus.class);
        } catch (RuntimeException exception) {
            throw unavailable();
        }
    }

    private AcquirerPaymentResult initialize(String path, String stan, Instant pspTimestamp, BigDecimal amount,
                                             String currency) {
        var payload = new AcquirerInitRequest(merchantId, amount, currency, stan, pspTimestamp);
        String signature = HmacSigner.sign(hmacSecret, canonical(stan, pspTimestamp, amount, currency));
        var request = HttpRequest.newBuilder(baseUri.resolve(path))
                .header("Content-Type", "application/json")
                .header("X-Psp-Signature", signature)
                .timeout(Duration.ofSeconds(10))
                .POST(HttpRequest.BodyPublishers.ofString(toJson(payload), StandardCharsets.UTF_8))
                .build();
        var response = send(request);
        if (response.statusCode() / 100 != 2) {
            throw unavailable();
        }
        return fromJson(response.body());
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private HttpResponse<String> send(HttpRequest request) {
        try {
            return http.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (IOException exception) {
            throw unavailable();
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw unavailable();
        }
    }

    private String canonical(String stan, Instant pspTimestamp, BigDecimal amount, String currency) {
        return merchantId + '|' + stan + '|' + pspTimestamp + '|' + amount.toPlainString() + '|' + currency;
    }

    private String toJson(AcquirerInitRequest payload) {
        try {
            return json.writeValueAsString(payload);
        } catch (RuntimeException exception) {
            throw new IllegalStateException("Could not encode the acquirer request.", exception);
        }
    }

    private AcquirerPaymentResult fromJson(String body) {
        try {
            return json.readValue(body, AcquirerPaymentResult.class);
        } catch (RuntimeException exception) {
            throw unavailable();
        }
    }

    private static PortalApiException unavailable() {
        return new PortalApiException(HttpStatus.BAD_GATEWAY, "acquirer_unavailable", "The acquiring bank is unavailable.");
    }

    private record AcquirerInitRequest(String merchantId, BigDecimal amount, String currency, String stan,
                                       Instant pspTimestamp) {

        @Override
        public String toString() {
            return "AcquirerInitRequest[redacted]";
        }
    }
}
