package rs.sep.psp.payment;

/**
 * Extension point for payment methods offered on the checkout page. A new payment method is added as a new
 * Spring component implementing this interface and living in this package, without changing any existing class.
 */
public interface PaymentMethodPlugin {

    PaymentMethodCode code();

    /**
     * Starts the method-specific flow for an already-initialized transaction and returns the URL the customer's
     * browser must be redirected to. Implementations persist their own correlation data on {@code transaction}.
     */
    String start(PaymentTransaction transaction, PaymentMethod method);
}
