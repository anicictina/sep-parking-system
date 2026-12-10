package rs.sep.bank.payment;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import rs.sep.bank.payment.PspPaymentDtos.InitializePaymentRequest;
import rs.sep.bank.payment.PspPaymentDtos.PaymentInitialized;
import rs.sep.bank.payment.PspPaymentDtos.PaymentStatusResponse;

/** Spec. tabela 2: PSP initializes a transaction with this bank and may later re-check its final status. */
@RestController
class PspPaymentController {

    private final PspPaymentService payments;

    PspPaymentController(PspPaymentService payments) {
        this.payments = payments;
    }

    @PostMapping("/api/psp/payments")
    ResponseEntity<PaymentInitialized> initialize(@RequestHeader("X-Psp-Signature") String signature,
                                                   @Valid @RequestBody InitializePaymentRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(payments.initialize(signature, request));
    }

    /** Spec. "2. Plaćanje QR kodom": same table-2 payload; PAYMENT_URL points to the IPS QR page. */
    @PostMapping("/api/psp/qr-payments")
    ResponseEntity<PaymentInitialized> initializeQr(@RequestHeader("X-Psp-Signature") String signature,
                                                     @Valid @RequestBody InitializePaymentRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(payments.initializeQr(signature, request));
    }

    /** Status for card and QR payments alike (MERCHANT_ID + STAN + PSP_TIMESTAMP, spec. tabela 2). */
    @GetMapping("/api/psp/payments/{stan}")
    PaymentStatusResponse status(@RequestHeader("X-Psp-Signature") String signature,
                                 @PathVariable String stan, @RequestParam String merchantId,
                                 @RequestParam String pspTimestamp) {
        return payments.status(signature, merchantId, stan, pspTimestamp);
    }
}
