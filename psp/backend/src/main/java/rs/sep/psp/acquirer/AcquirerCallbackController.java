package rs.sep.psp.acquirer;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Public routes used by the Acquirer bank: server-to-server status notification and the customer's return redirect. */
@RestController
class AcquirerCallbackController {

    private final AcquirerCallbackService callbacks;

    AcquirerCallbackController(AcquirerCallbackService callbacks) {
        this.callbacks = callbacks;
    }

    @PostMapping("/api/acquirer/notifications")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void notify(@RequestHeader("X-Psp-Signature") String signature, @RequestBody AcquirerNotification notification) {
        callbacks.handleNotification(signature, notification);
    }

    @GetMapping("/api/acquirer/return/{paymentId}")
    ResponseEntity<Void> returnFromAcquirer(@PathVariable String paymentId) {
        return ResponseEntity.status(HttpStatus.SEE_OTHER).location(callbacks.resolveReturnUrl(paymentId)).build();
    }
}
