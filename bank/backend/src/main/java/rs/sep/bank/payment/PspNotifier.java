package rs.sep.bank.payment;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import tools.jackson.databind.ObjectMapper;

/**
 * Spec. korak 6: the bank forwards STAN, GLOBAL_TRANSACTION_ID, ACQUIRER_TIMESTAMP and the final status to the
 * PSP before redirecting the customer's browser back, so the PSP never depends solely on that redirect.
 */
@Component
class PspNotifier {

    private final HttpClient http = HttpClient.newHttpClient();
    private final ObjectMapper json;
    private final String notifyUrl;
    private final String returnBaseUrl;

    PspNotifier(ObjectMapper json, @Value("${bank.psp.notify-url}") String notifyUrl,
               @Value("${bank.psp.return-base-url}") String returnBaseUrl) {
        if (notifyUrl.isBlank() || returnBaseUrl.isBlank()) {
            throw new IllegalStateException("Configure BANK_PSP_NOTIFY_URL and BANK_PSP_RETURN_BASE_URL");
        }
        this.json = json;
        this.notifyUrl = notifyUrl;
        this.returnBaseUrl = returnBaseUrl;
    }

    void notifyPsp(PaymentRequest paymentRequest) {
        var body = new Notification(paymentRequest.getStan(), paymentRequest.getPaymentId(),
                paymentRequest.getStatus().name(), paymentRequest.getGlobalTransactionId(),
                paymentRequest.getAcquirerTimestamp());
        String canonical = body.stan() + '|' + body.paymentId() + '|' + body.status() + '|'
                + body.globalTransactionId() + '|' + body.acquirerTimestamp();
        String signature = HmacSigner.sign(paymentRequest.getBankMerchant().getHmacSecret(), canonical);
        try {
            var request = HttpRequest.newBuilder(URI.create(notifyUrl))
                    .header("Content-Type", "application/json")
                    .header("X-Psp-Signature", signature)
                    .timeout(Duration.ofSeconds(5))
                    .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body), StandardCharsets.UTF_8))
                    .build();
            http.send(request, HttpResponse.BodyHandlers.discarding());
        } catch (IOException | RuntimeException exception) {
            // The PSP can still reconcile the status later via GET /api/psp/payments/{stan}.
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        }
    }

    /**
     * Notifies the PSP only once the surrounding transaction has committed, so the PSP never learns about an
     * outcome that is later rolled back, and a status query it makes right away already sees the final status.
     */
    void notifyPspAfterCommit(PaymentRequest paymentRequest) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            notifyPsp(paymentRequest);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                notifyPsp(paymentRequest);
            }
        });
    }

    String returnUrl(String paymentId) {
        return returnBaseUrl + "/" + paymentId;
    }

    private record Notification(String stan, String paymentId, String status, java.util.UUID globalTransactionId,
                                java.time.Instant acquirerTimestamp) {
    }
}
