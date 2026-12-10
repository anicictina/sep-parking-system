package rs.sep.bank.payment;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rs.sep.bank.fx.ExchangeRateService;
import rs.sep.bank.merchant.BankMerchant;
import rs.sep.bank.merchant.BankMerchantRepository;
import rs.sep.bank.payment.PspPaymentDtos.InitializePaymentRequest;
import rs.sep.bank.payment.PspPaymentDtos.PaymentInitialized;
import rs.sep.bank.payment.PspPaymentDtos.PaymentStatusResponse;
import rs.sep.bank.qr.IpsQrCode;
import rs.sep.bank.qr.IpsQrFormat;
import rs.sep.bank.qr.Mod97;
import rs.sep.bank.web.BankApiException;

@Service
class PspPaymentService {

    private static final int REFERENCE_DIGITS = 12;

    private final BankMerchantRepository merchants;
    private final PaymentRequestRepository paymentRequests;
    private final ExchangeRateService exchangeRates;
    private final String formBaseUrl;
    private final Duration formTtl;
    private final String qrPaymentCode;
    private final String qrPurpose;
    private final SecureRandom random = new SecureRandom();

    PspPaymentService(BankMerchantRepository merchants, PaymentRequestRepository paymentRequests,
                      ExchangeRateService exchangeRates,
                      @Value("${bank.form.base-url}") String formBaseUrl, @Value("${bank.form.ttl}") Duration formTtl,
                      @Value("${bank.qr.payment-code}") String qrPaymentCode,
                      @Value("${bank.qr.purpose}") String qrPurpose) {
        this.merchants = merchants;
        this.paymentRequests = paymentRequests;
        this.exchangeRates = exchangeRates;
        this.formBaseUrl = formBaseUrl;
        this.formTtl = formTtl;
        this.qrPaymentCode = qrPaymentCode;
        this.qrPurpose = qrPurpose;
    }

    @Transactional
    PaymentInitialized initialize(String signature, InitializePaymentRequest request) {
        var merchant = authenticate(signature, request);
        var existing = paymentRequests.findByStan(request.stan());
        if (existing.isPresent()) {
            return toInitialized(requireChannel(existing.get(), PaymentChannel.CARD));
        }

        var paymentRequest = new PaymentRequest(merchant, request.stan(), request.pspTimestamp(), newPaymentId(),
                request.amount(), request.currency(), Instant.now().plus(formTtl));
        paymentRequests.save(paymentRequest);
        return toInitialized(paymentRequest);
    }

    /**
     * Spec. "2. Plaćanje QR kodom": the same table-2 request as for cards, but korak 4 shows an NBS IPS QR code.
     * The amount is converted to RSD by the bank's exchange rate, because NBS IPS only supports RSD.
     */
    @Transactional
    PaymentInitialized initializeQr(String signature, InitializePaymentRequest request) {
        var merchant = authenticate(signature, request);
        var existing = paymentRequests.findByStan(request.stan());
        if (existing.isPresent()) {
            return toInitialized(requireChannel(existing.get(), PaymentChannel.QR));
        }

        var payee = merchant.getPayeeAccount();
        if (payee == null || payee.getAccountNumber() == null) {
            throw new BankApiException(HttpStatus.SERVICE_UNAVAILABLE, "qr_not_configured",
                    "QR payments are not configured for this merchant.");
        }
        var conversion = exchangeRates.toRsd(request.amount(), request.currency());
        if (conversion.rsdAmount().signum() <= 0) {
            throw new BankApiException(HttpStatus.BAD_REQUEST, "invalid_request", "Amount is too small.");
        }

        String reference = newReference();
        String payload = IpsQrFormat.generate(new IpsQrCode(payee.getAccountNumber(), payee.getOwnerName(),
                conversion.rsdAmount(), null, qrPaymentCode, qrPurpose, reference));
        var paymentRequest = PaymentRequest.qr(merchant, request.stan(), request.pspTimestamp(), newPaymentId(),
                request.amount(), request.currency(), Instant.now().plus(formTtl), payee, reference, payload,
                conversion.rsdAmount(), conversion.quote().rate());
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

    private BankMerchant authenticate(String signature, InitializePaymentRequest request) {
        var merchant = merchants.findByMerchantId(request.merchantId()).orElseThrow(PspPaymentService::unauthorized);
        String canonical = request.merchantId() + '|' + request.stan() + '|' + request.pspTimestamp() + '|'
                + request.amount().toPlainString() + '|' + request.currency();
        if (!HmacSigner.matches(merchant.getHmacSecret(), canonical, signature)) {
            throw unauthorized();
        }
        return merchant;
    }

    private static PaymentRequest requireChannel(PaymentRequest paymentRequest, PaymentChannel channel) {
        if (paymentRequest.getChannel() != channel) {
            throw new BankApiException(HttpStatus.CONFLICT, "stan_already_used",
                    "STAN was already used for a different payment channel.");
        }
        return paymentRequest;
    }

    private String newPaymentId() {
        byte[] tokenBytes = new byte[32];
        random.nextBytes(tokenBytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(tokenBytes);
    }

    /** Model 97 "poziv na broj": "97" + 2 control digits + 12 random digits, unique per payment request. */
    private String newReference() {
        for (int attempt = 0; attempt < 5; attempt++) {
            var digits = new StringBuilder(REFERENCE_DIGITS);
            for (int i = 0; i < REFERENCE_DIGITS; i++) {
                digits.append(random.nextInt(10));
            }
            String reference = "97" + Mod97.model97Reference(digits.toString());
            if (!paymentRequests.existsByQrReference(reference)) {
                return reference;
            }
        }
        throw new IllegalStateException("Could not allocate a unique payment reference.");
    }

    private PaymentInitialized toInitialized(PaymentRequest paymentRequest) {
        String path = paymentRequest.getChannel() == PaymentChannel.QR ? "/qr/" : "/pay/";
        return new PaymentInitialized(paymentRequest.getPaymentId(), formBaseUrl + path + paymentRequest.getPaymentId());
    }

    private static BankApiException unauthorized() {
        return new BankApiException(HttpStatus.UNAUTHORIZED, "invalid_signature", "PSP credentials are invalid.");
    }
}
