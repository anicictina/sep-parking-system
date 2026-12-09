package rs.sep.psp.payment;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rs.sep.psp.audit.AuditEventType;
import rs.sep.psp.audit.AuditOutcome;
import rs.sep.psp.audit.PortalAuditService;
import rs.sep.psp.identity.PortalPrincipal;
import rs.sep.psp.merchant.MerchantRepository;
import rs.sep.psp.web.PortalApiException;

@Service
public class MerchantPaymentMethodService {

    private final MerchantRepository merchants;
    private final PaymentMethodRepository methods;
    private final MerchantPaymentMethodRepository subscriptions;
    private final PortalAuditService audit;

    MerchantPaymentMethodService(MerchantRepository merchants, PaymentMethodRepository methods,
                                 MerchantPaymentMethodRepository subscriptions, PortalAuditService audit) {
        this.merchants = merchants;
        this.methods = methods;
        this.subscriptions = subscriptions;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public List<PaymentMethodState> catalog(UUID merchantId) {
        Map<PaymentMethodCode, Boolean> activeByCode = subscriptions.findSubscriptions(merchantId).stream()
                .collect(Collectors.toMap(subscription -> subscription.getPaymentMethod().getCode(),
                        MerchantPaymentMethod::isActive));
        return methods.findAllByOrderByCodeAsc().stream()
                .map(method -> new PaymentMethodState(method.getCode(), method.isAvailable(),
                        activeByCode.containsKey(method.getCode()), Boolean.TRUE.equals(activeByCode.get(method.getCode()))))
                .toList();
    }

    @Transactional
    public PaymentMethodState setActive(PortalPrincipal principal, PaymentMethodCode code, boolean active) {
        UUID merchantId = principal.merchantId();
        // Lock the merchant before reading its subscriptions so concurrent writes see the previous commit.
        var merchant = merchants.lockById(merchantId).orElseThrow(() ->
                new PortalApiException(HttpStatus.NOT_FOUND, "merchant_not_found", "Merchant was not found."));
        var method = methods.findByCode(code).orElseThrow(() ->
                new PortalApiException(HttpStatus.NOT_FOUND, "payment_method_not_found", "Payment method was not found."));
        var existing = subscriptions.findByMerchantIdAndPaymentMethodCode(merchantId, code);

        if (active && !method.isAvailable()) {
            throw new PortalApiException(HttpStatus.CONFLICT, "payment_method_unavailable", "Payment method is unavailable.");
        }
        if (existing.isEmpty()) {
            if (!active) {
                throw new PortalApiException(HttpStatus.NOT_FOUND, "subscription_not_found", "Subscription was not found.");
            }
            subscriptions.save(new MerchantPaymentMethod(merchant, method));
        } else {
            var subscription = existing.get();
            if (subscription.isActive() == active) {
                return new PaymentMethodState(code, method.isAvailable(), true, active);
            }
            if (active) {
                subscription.activate();
            } else {
                if (method.isAvailable()
                        && subscriptions.countByMerchantIdAndActiveTrueAndPaymentMethodAvailableTrue(merchantId) <= 1) {
                    throw new PortalApiException(HttpStatus.CONFLICT, "last_available_method",
                            "At least one available payment method must remain active.");
                }
                subscription.deactivate();
            }
        }

        audit.record(AuditEventType.PAYMENT_METHOD_CHANGE, AuditOutcome.SUCCESS, principal.id(), merchantId);
        return new PaymentMethodState(code, method.isAvailable(), true, active);
    }

    public record PaymentMethodState(PaymentMethodCode code, boolean available, boolean subscribed, boolean active) {
    }
}
