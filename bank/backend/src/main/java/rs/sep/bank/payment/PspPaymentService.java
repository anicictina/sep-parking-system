package rs.sep.bank.payment;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rs.sep.bank.merchant.BankMerchantRepository;
import rs.sep.bank.payment.PspPaymentDtos.InitializePaymentRequest;
import rs.sep.bank.payment.PspPaymentDtos.PaymentInitialized;
import rs.sep.bank.payment.PspPaymentDtos.PaymentStatusResponse;
import rs.sep.bank.web.BankApiException;

@Service
class PspPaymentService {

    private final BankMerchantRepository merchants;
    private final PaymentRequestRepository paymentRequests;
    private final String formBaseUrl;
    private final Duration formTtl;
    private final SecureRandom random = new SecureRandom();

    PspPaymentService(BankMerchantRepository merchants, PaymentRequestRepository paymentRequests,
                      @Value("${bank.form.base-url}") String formBaseUrl, @Value("${bank.form.ttl}") Duration formTtl) {
        this.merchants = merchants;
        this.paymentRequests = paymentRequests;
        this.formBaseUrl = formBaseUrl;
        this.formTtl = formTtl;
    }

    @Transactional
    PaymentInitialized initialize(String signature, InitializePaymentRequest request) {
        var merchant = merchants.findByMerchantId(request.merchantId()).orElseThrow(PspPaymentService::unauthorized);
        String canonical = request.merchantId() + '|' + request.stan() + '|' + request.pspTimestamp() + '|'
                + request.amount().toPlainString() + '|' + request.currency();
        if (!HmacSigner.matches(merchant.getHmacSecret(), canonical, signature)) {
            throw unauthorized();
        }

        var existing = paymentRequests.findByStan(request.stan());
        if (existing.isPresent()) {
            return toInitialized(existing.get());
        }

        byte[] tokenBytes = new byte[32];
        random.nextBytes(tokenBytes);
        String paymentId = Base64.getUrlEncoder().withoutPadding().encodeToString(tokenBytes);
        var paymentRequest = new PaymentRequest(merchant, request.stan(), request.pspTimestamp(), paymentId,
                request.amount(), request.currency(), Instant.now().plus(formTtl));
        paymentRequests.save(paymentRequest);
        return toInitialized(paymentRequest);
    }

    @Transactional(readOnly = true)
    PaymentStatusResponse status(String signature, String merchantId, String stan, String pspTimestamp) {
        var merchant = merchants.findByMerchantId(merchantId).orElseThrow(PspPaymentService::unauthorized);
        String canonical = merchantId + '|' + stan + '|' + pspTimestamp;
        if (!HmacSigner.matches(merchant.getHmacSecret(), canonical, signature)) {
            throw unauthorized();
        }
        var paymentRequest = paymentRequests.findByStan(stan)
                .filter(candidate -> candidate.getBankMerchant().getId().equals(merchant.getId()))
                .orElseThrow(() -> new BankApiException(HttpStatus.NOT_FOUND, "payment_not_found", "Payment was not found."));
        return new PaymentStatusResponse(paymentRequest.getStan(), paymentRequest.getPaymentId(),
                paymentRequest.effectiveStatus(Instant.now()).name(), paymentRequest.getGlobalTransactionId(),
                paymentRequest.getAcquirerTimestamp());
    }

    private PaymentInitialized toInitialized(PaymentRequest paymentRequest) {
        return new PaymentInitialized(paymentRequest.getPaymentId(), formBaseUrl + "/pay/" + paymentRequest.getPaymentId());
    }

    private static BankApiException unauthorized() {
        return new BankApiException(HttpStatus.UNAUTHORIZED, "invalid_signature", "PSP credentials are invalid.");
    }
}
