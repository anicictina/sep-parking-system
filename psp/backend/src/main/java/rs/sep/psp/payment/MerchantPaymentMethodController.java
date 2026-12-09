package rs.sep.psp.payment;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import rs.sep.psp.identity.PortalPrincipal;
import rs.sep.psp.payment.MerchantPaymentMethodService.PaymentMethodState;

@RestController
class MerchantPaymentMethodController {

    private final MerchantPaymentMethodRepository subscriptions;
    private final MerchantPaymentMethodService methods;

    MerchantPaymentMethodController(MerchantPaymentMethodRepository subscriptions, MerchantPaymentMethodService methods) {
        this.subscriptions = subscriptions;
        this.methods = methods;
    }

    @GetMapping("/api/merchant/payment-methods")
    List<PaymentMethodResponse> offeredMethods(@AuthenticationPrincipal PortalPrincipal principal) {
        return subscriptions.findOfferedMethods(principal.merchantId()).stream()
                .map(method -> new PaymentMethodResponse(method.getCode()))
                .toList();
    }

    record PaymentMethodResponse(PaymentMethodCode code) {
    }

    @GetMapping("/api/merchant/payment-methods/catalog")
    List<PaymentMethodState> catalog(@AuthenticationPrincipal PortalPrincipal principal) {
        return methods.catalog(principal.merchantId());
    }

    @PutMapping("/api/merchant/payment-methods/{code}")
    PaymentMethodState update(@AuthenticationPrincipal PortalPrincipal principal, @PathVariable PaymentMethodCode code,
                              @Valid @RequestBody UpdatePaymentMethod request) {
        return methods.setActive(principal, code, request.active());
    }

    record UpdatePaymentMethod(@NotNull Boolean active) {
    }
}
