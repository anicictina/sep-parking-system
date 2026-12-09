package rs.sep.psp.checkout;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import rs.sep.psp.checkout.CheckoutDtos.CheckoutSelection;
import rs.sep.psp.checkout.CheckoutDtos.CheckoutView;
import rs.sep.psp.checkout.CheckoutDtos.SelectMethodRequest;

/** Public, unauthenticated routes used by the customer's browser during checkout. */
@RestController
@RequestMapping("/api/checkout")
class CheckoutController {

    private final CheckoutService checkout;

    CheckoutController(CheckoutService checkout) {
        this.checkout = checkout;
    }

    @GetMapping("/{token}")
    CheckoutView view(@PathVariable String token) {
        return checkout.view(token);
    }

    @PostMapping("/{token}/method")
    CheckoutSelection selectMethod(@PathVariable String token, @Valid @RequestBody SelectMethodRequest request) {
        return checkout.selectMethod(token, request.code());
    }
}
