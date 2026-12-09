package rs.sep.psp.merchantapi;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import rs.sep.psp.merchantapi.PaymentInitializationDtos.InitializeTransactionRequest;
import rs.sep.psp.merchantapi.PaymentInitializationDtos.TransactionInitialized;
import rs.sep.psp.merchantapi.PaymentInitializationDtos.TransactionStatusResponse;

/** Server-to-server API used by a client (e.g. the parking system) to initialize a card transaction. */
@RestController
@RequestMapping("/api/payments")
class PaymentInitializationController {

    private final PaymentInitializationService payments;

    PaymentInitializationController(PaymentInitializationService payments) {
        this.payments = payments;
    }

    @PostMapping
    ResponseEntity<TransactionInitialized> initialize(@RequestHeader("X-Psp-Merchant-Id") String merchantId,
                                                       @RequestHeader("X-Psp-Api-Key") String apiKey,
                                                       @Valid @RequestBody InitializeTransactionRequest request) {
        var outcome = payments.initialize(merchantId, apiKey, request);
        return ResponseEntity.status(outcome.created() ? HttpStatus.CREATED : HttpStatus.OK).body(outcome.body());
    }

    @GetMapping("/{merchantOrderId}")
    TransactionStatusResponse status(@RequestHeader("X-Psp-Merchant-Id") String merchantId,
                                     @RequestHeader("X-Psp-Api-Key") String apiKey,
                                     @PathVariable String merchantOrderId) {
        return payments.status(merchantId, apiKey, merchantOrderId);
    }
}
