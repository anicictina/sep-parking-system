package rs.sep.psp.acquirer;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import rs.sep.psp.merchant.MerchantIntegration;
import rs.sep.psp.merchant.MerchantIntegrationRepository;
import rs.sep.psp.payment.PaymentTransaction;
import rs.sep.psp.web.PortalApiException;
import tools.jackson.databind.ObjectMapper;

/** Spec. korak 6: PSP koristi API klijenta (parking sistema) da prikaže ishod plaćanja kupcu. */
@Component
class MerchantNotifier {

    private final MerchantIntegrationRepository integrations;
    private final ObjectMapper json;
    private final HttpClient http = HttpClient.newHttpClient();

    MerchantNotifier(MerchantIntegrationRepository integrations, ObjectMapper json) {
        this.integrations = integrations;
        this.json = json;
    }

    /** Asynchronous w.r.t. the customer's browser redirect: a direct server-to-server call made from the
     * notification handler, decoupled from how the customer's browser eventually returns. */
    void notifyMerchant(PaymentTransaction transaction) {
        var integration = requireIntegration(transaction);
        try {
            var payload = new MerchantCallbackPayload(transaction.getMerchantOrderId(), transaction.getStatus().name(),
                    transaction.getGlobalTransactionId());
            var request = HttpRequest.newBuilder(URI.create(integration.getCallbackUrl()))
                    .header("Content-Type", "application/json")
                    .timeout(Duration.ofSeconds(5))
                    .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(payload), StandardCharsets.UTF_8))
                    .build();
            http.send(request, HttpResponse.BodyHandlers.discarding());
            transaction.markCallbackDelivered();
        } catch (IOException | RuntimeException exception) {
            // Delivery is attempted once; retrying an undelivered callback is handled by later special-case work.
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        }
    }

    URI redirectTarget(PaymentTransaction transaction) {
        var integration = requireIntegration(transaction);
        String target = switch (transaction.getStatus()) {
            case SUCCEEDED -> integration.getSuccessUrl();
            case FAILED, CANCELED -> integration.getFailedUrl();
            default -> integration.getErrorUrl();
        };
        String separator = target.contains("?") ? "&" : "?";
        String query = "merchantOrderId=" + encode(transaction.getMerchantOrderId())
                + "&status=" + encode(transaction.getStatus().name());
        return URI.create(target + separator + query);
    }

    private MerchantIntegration requireIntegration(PaymentTransaction transaction) {
        return integrations.findByMerchantId(transaction.getMerchant().getId()).orElseThrow(() ->
                new PortalApiException(HttpStatus.INTERNAL_SERVER_ERROR, "integration_missing",
                        "Merchant integration was not found."));
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private record MerchantCallbackPayload(String merchantOrderId, String status, String globalTransactionId) {
    }
}
