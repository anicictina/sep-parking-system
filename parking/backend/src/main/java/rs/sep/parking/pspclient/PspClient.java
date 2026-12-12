package rs.sep.parking.pspclient;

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
import rs.sep.parking.pspclient.PspDtos.InitializeTransactionRequest;
import rs.sep.parking.pspclient.PspDtos.PspTransactionInitialized;
import rs.sep.parking.pspclient.PspDtos.PspTransactionStatus;
import rs.sep.parking.web.ParkingApiException;
import tools.jackson.databind.ObjectMapper;

/** Parking sistem kao PSP-ov klijent (spec. "Online parking sistem kreira nalog za parking i zahtev za
 * inicijalizaciju transakcije"). Isti ugovor koji je ranije odigravala scripts/demo-card-payment.ps1. */
@Component
public class PspClient {

    private final HttpClient http = HttpClient.newHttpClient();
    private final ObjectMapper json;
    private final URI baseUri;
    private final String merchantId;
    private final String apiSecret;

    PspClient(ObjectMapper json, @Value("${parking.psp.base-url}") String baseUrl,
              @Value("${parking.psp.merchant-id}") String merchantId,
              @Value("${parking.psp.api-secret}") String apiSecret) {
        if (baseUrl.isBlank()) {
            throw new IllegalStateException("Configure PARKING_PSP_BASE_URL");
        }
        if (merchantId.isBlank()) {
            throw new IllegalStateException("Configure PARKING_PSP_MERCHANT_ID");
        }
        if (apiSecret.isBlank()) {
            throw new IllegalStateException("Configure PARKING_PSP_API_SECRET");
        }
        this.json = json;
        this.baseUri = URI.create(baseUrl);
        this.merchantId = merchantId;
        this.apiSecret = apiSecret;
    }

    public PspTransactionInitialized initializeTransaction(BigDecimal amount, String currency, String merchantOrderId,
                                                           Instant merchantTimestamp) {
        var payload = new InitializeTransactionRequest(amount, currency, merchantOrderId, merchantTimestamp);
        var request = HttpRequest.newBuilder(baseUri.resolve("/api/payments"))
                .header("Content-Type", "application/json")
                .header("X-Psp-Merchant-Id", merchantId)
                .header("X-Psp-Api-Key", apiSecret)
                .timeout(Duration.ofSeconds(10))
                .POST(HttpRequest.BodyPublishers.ofString(toJson(payload), StandardCharsets.UTF_8))
                .build();
        var response = send(request);
        if (response.statusCode() / 100 != 2) {
            throw unavailable();
        }
        return fromJson(response.body(), PspTransactionInitialized.class);
    }

    /** Spec. "klijent naknadno proveri konacan status transakcije" (kasnjenje potvrde) - koristi se i kao
     * nezavisna provera istinitog statusa kad stigne callback (vidi SessionCallbackController). */
    public PspTransactionStatus checkStatus(String merchantOrderId) {
        var request = HttpRequest.newBuilder(baseUri.resolve("/api/payments/" + encode(merchantOrderId)))
                .header("X-Psp-Merchant-Id", merchantId)
                .header("X-Psp-Api-Key", apiSecret)
                .timeout(Duration.ofSeconds(10))
                .GET()
                .build();
        var response = send(request);
        if (response.statusCode() / 100 != 2) {
            throw unavailable();
        }
        return fromJson(response.body(), PspTransactionStatus.class);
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

    private String toJson(InitializeTransactionRequest payload) {
        try {
            return json.writeValueAsString(payload);
        } catch (RuntimeException exception) {
            throw new IllegalStateException("Could not encode the PSP request.", exception);
        }
    }

    private <T> T fromJson(String body, Class<T> type) {
        try {
            return json.readValue(body, type);
        } catch (RuntimeException exception) {
            throw unavailable();
        }
    }

    private static ParkingApiException unavailable() {
        return new ParkingApiException(HttpStatus.BAD_GATEWAY, "psp_unavailable", "The PSP is unavailable.");
    }
}
