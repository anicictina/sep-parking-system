package rs.sep.psp.checkout;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rs.sep.psp.audit.AuditEventType;
import rs.sep.psp.audit.AuditOutcome;
import rs.sep.psp.audit.PortalAuditService;
import rs.sep.psp.checkout.CheckoutDtos.CheckoutSelection;
import rs.sep.psp.checkout.CheckoutDtos.CheckoutView;
import rs.sep.psp.payment.MerchantPaymentMethodRepository;
import rs.sep.psp.payment.PaymentMethod;
import rs.sep.psp.payment.PaymentMethodCode;
import rs.sep.psp.payment.PaymentMethodPlugin;
import rs.sep.psp.payment.PaymentMethodRepository;
import rs.sep.psp.payment.PaymentTransaction;
import rs.sep.psp.payment.PaymentTransactionRepository;
import rs.sep.psp.payment.PaymentTransactionStatus;
import rs.sep.psp.web.PortalApiException;

/** The PSP checkout page where the customer picks one of the client's subscribed payment methods. */
@Service
class CheckoutService {

    private final PaymentTransactionRepository transactions;
    private final MerchantPaymentMethodRepository subscriptions;
    private final PaymentMethodRepository methods;
    private final PortalAuditService audit;
    private final Map<PaymentMethodCode, PaymentMethodPlugin> plugins;

    CheckoutService(PaymentTransactionRepository transactions, MerchantPaymentMethodRepository subscriptions,
                    PaymentMethodRepository methods, List<PaymentMethodPlugin> plugins, PortalAuditService audit) {
        this.transactions = transactions;
        this.subscriptions = subscriptions;
        this.methods = methods;
        this.audit = audit;
        this.plugins = plugins.stream().collect(Collectors.toMap(PaymentMethodPlugin::code, Function.identity()));
    }

    @Transactional(readOnly = true)
    CheckoutView view(String token) {
        var transaction = transactions.findByCheckoutToken(token).orElseThrow(CheckoutService::notFound);
        List<PaymentMethodCode> offered = transaction.getPaymentMethod() != null
                ? List.of(transaction.getPaymentMethod().getCode())
                : offeredMethods(transaction);
        return new CheckoutView(transaction.getId(), transaction.getMerchant().getName(), transaction.getAmount(),
                transaction.getCurrency(), transaction.effectiveStatus(Instant.now()).name(), offered);
    }

    @Transactional
    CheckoutSelection selectMethod(String token, PaymentMethodCode code) {
        var transaction = transactions.lockByCheckoutToken(token).orElseThrow(CheckoutService::notFound);

        if (transaction.getPaymentMethod() != null) {
            if (transaction.getPaymentMethod().getCode() == code && transaction.getPaymentUrl() != null) {
                return new CheckoutSelection(transaction.getPaymentUrl());
            }
            throw new PortalApiException(HttpStatus.CONFLICT, "payment_method_already_selected",
                    "A payment method was already selected for this checkout session.");
        }
        if (transaction.getStatus() != PaymentTransactionStatus.PENDING) {
            throw new PortalApiException(HttpStatus.CONFLICT, "checkout_closed", "Checkout session is no longer active.");
        }
        if (transaction.isExpired(Instant.now())) {
            transaction.expire();
            throw new PortalApiException(HttpStatus.CONFLICT, "checkout_expired", "Checkout session has expired.");
        }

        boolean offered = offeredMethods(transaction).contains(code);
        var plugin = plugins.get(code);
        if (!offered || plugin == null) {
            throw new PortalApiException(HttpStatus.CONFLICT, "payment_method_unavailable",
                    "Payment method is not offered for this checkout session.");
        }
        var method = methods.findByCode(code).orElseThrow(() ->
                new PortalApiException(HttpStatus.NOT_FOUND, "payment_method_not_found", "Payment method was not found."));

        String redirectUrl = plugin.start(transaction, method);
        audit.record(AuditEventType.PAYMENT_TRANSACTION_UPDATE, AuditOutcome.SUCCESS, null,
                transaction.getMerchant().getId(), transaction.getId());
        return new CheckoutSelection(redirectUrl);
    }

    private List<PaymentMethodCode> offeredMethods(PaymentTransaction transaction) {
        return subscriptions.findOfferedMethods(transaction.getMerchant().getId()).stream()
                .map(PaymentMethod::getCode)
                .filter(plugins::containsKey)
                .toList();
    }

    private static PortalApiException notFound() {
        return new PortalApiException(HttpStatus.NOT_FOUND, "checkout_not_found", "Checkout session was not found.");
    }
}
