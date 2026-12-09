package rs.sep.psp.merchantapi;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rs.sep.psp.audit.AuditEventType;
import rs.sep.psp.audit.AuditOutcome;
import rs.sep.psp.audit.PortalAuditService;
import rs.sep.psp.merchant.MerchantRepository;
import rs.sep.psp.merchantapi.PaymentInitializationDtos.InitializeTransactionRequest;
import rs.sep.psp.merchantapi.PaymentInitializationDtos.TransactionInitialized;
import rs.sep.psp.merchantapi.PaymentInitializationDtos.TransactionStatusResponse;
import rs.sep.psp.payment.PaymentTransaction;
import rs.sep.psp.payment.PaymentTransactionRepository;
import rs.sep.psp.payment.PaymentTransactionStatus;
import rs.sep.psp.web.PortalApiException;

@Service
class PaymentInitializationService {

    private final MerchantApiKeyAuthenticator authenticator;
    private final PaymentTransactionRepository transactions;
    private final MerchantRepository merchants;
    private final PortalAuditService audit;
    private final String checkoutBaseUrl;
    private final Duration checkoutTtl;
    private final SecureRandom random = new SecureRandom();

    PaymentInitializationService(MerchantApiKeyAuthenticator authenticator, PaymentTransactionRepository transactions,
                                 MerchantRepository merchants, PortalAuditService audit,
                                 @Value("${psp.checkout.base-url}") String checkoutBaseUrl,
                                 @Value("${psp.checkout.ttl}") Duration checkoutTtl) {
        if (checkoutBaseUrl.isBlank()) {
            throw new IllegalStateException("Configure PSP_PUBLIC_BASE_URL");
        }
        this.authenticator = authenticator;
        this.transactions = transactions;
        this.merchants = merchants;
        this.audit = audit;
        this.checkoutBaseUrl = checkoutBaseUrl;
        this.checkoutTtl = checkoutTtl;
    }

    @Transactional
    InitializationOutcome initialize(String apiKeyId, String apiKeySecret, InitializeTransactionRequest request) {
        UUID merchantId = authenticator.authenticate(apiKeyId, apiKeySecret);
        var existing = transactions.findByMerchantIdAndMerchantOrderId(merchantId, request.merchantOrderId());
        if (existing.isPresent()) {
            return new InitializationOutcome(toInitialized(existing.get()), false);
        }

        byte[] tokenBytes = new byte[32];
        random.nextBytes(tokenBytes);
        String checkoutToken = Base64.getUrlEncoder().withoutPadding().encodeToString(tokenBytes);
        Instant expiresAt = Instant.now().plus(checkoutTtl);
        var merchant = merchants.getReferenceById(merchantId);
        var transaction = new PaymentTransaction(merchant, request.merchantOrderId(), request.amount(),
                request.currency(), request.merchantTimestamp(), checkoutToken, expiresAt);
        transactions.save(transaction);
        audit.record(AuditEventType.PAYMENT_TRANSACTION_UPDATE, AuditOutcome.SUCCESS, null, merchantId, transaction.getId());
        return new InitializationOutcome(toInitialized(transaction), true);
    }

    @Transactional(readOnly = true)
    TransactionStatusResponse status(String apiKeyId, String apiKeySecret, String merchantOrderId) {
        UUID merchantId = authenticator.authenticate(apiKeyId, apiKeySecret);
        var transaction = transactions.findByMerchantIdAndMerchantOrderId(merchantId, merchantOrderId)
                .orElseThrow(() -> new PortalApiException(HttpStatus.NOT_FOUND, "transaction_not_found",
                        "Transaction was not found."));
        PaymentTransactionStatus status = transaction.effectiveStatus(Instant.now());
        return new TransactionStatusResponse(transaction.getMerchantOrderId(), status.name(),
                transaction.getGlobalTransactionId(), transaction.getUpdatedAt());
    }

    private TransactionInitialized toInitialized(PaymentTransaction transaction) {
        String checkoutUrl = checkoutBaseUrl + "/checkout/" + transaction.getCheckoutToken();
        return new TransactionInitialized(transaction.getId(), transaction.effectiveStatus(Instant.now()).name(), checkoutUrl,
                transaction.getExpiresAt());
    }

    record InitializationOutcome(TransactionInitialized body, boolean created) {
    }
}
