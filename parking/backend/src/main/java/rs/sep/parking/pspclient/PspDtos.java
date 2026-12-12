package rs.sep.parking.pspclient;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public final class PspDtos {

    private PspDtos() {
    }

    /** Spec. tabela 1 (deo koji klijent salje sa svakim zahtevom): MERCHANT_ID/API_KEY putuju kao zaglavlja,
     * SUCCESS_URL/FAILED_URL/ERROR_URL/CALLBACK_URL su vec konfigurisani na PSP integraciji. */
    record InitializeTransactionRequest(BigDecimal amount, String currency, String merchantOrderId,
                                        Instant merchantTimestamp) {

        @Override
        public String toString() {
            return "InitializeTransactionRequest[redacted]";
        }
    }

    public record PspTransactionInitialized(UUID transactionId, String status, String checkoutUrl, Instant expiresAt) {
    }

    public record PspTransactionStatus(String merchantOrderId, String status, String globalTransactionId,
                                       Instant updatedAt) {
    }
}
