package rs.sep.psp.payment;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import rs.sep.psp.merchant.Merchant;

@Entity
@Table(name = "payment_transactions")
public class PaymentTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "merchant_id", nullable = false, updatable = false)
    private Merchant merchant;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "payment_method_id")
    private PaymentMethod paymentMethod;

    @Column(nullable = false, updatable = false, length = 128)
    private String merchantOrderId;

    @Column(nullable = false, updatable = false, precision = 19, scale = 4)
    private BigDecimal amount;

    @Column(nullable = false, updatable = false, length = 3)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private PaymentTransactionStatus status;

    @Column(nullable = false, updatable = false)
    private Instant merchantTimestamp;

    @Column(nullable = false, updatable = false, unique = true, length = 64)
    private String checkoutToken;

    @Column(unique = true, length = 40)
    private String stan;

    private Instant pspTimestamp;

    @Column(length = 80, unique = true)
    private String paymentId;

    @Column(length = 2048)
    private String paymentUrl;

    @Column(length = 80)
    private String globalTransactionId;

    private Instant acquirerTimestamp;

    private Instant callbackDeliveredAt;

    @Column(nullable = false)
    private Instant expiresAt;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    protected PaymentTransaction() {
    }

    public PaymentTransaction(Merchant merchant, String merchantOrderId, BigDecimal amount, String currency,
                              Instant merchantTimestamp, String checkoutToken, Instant expiresAt) {
        this.merchant = merchant;
        this.merchantOrderId = merchantOrderId;
        this.amount = amount;
        this.currency = currency;
        this.merchantTimestamp = merchantTimestamp;
        this.checkoutToken = checkoutToken;
        this.status = PaymentTransactionStatus.PENDING;
        this.expiresAt = expiresAt;
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    void selectMethod(PaymentMethod method, String stan, Instant pspTimestamp, String paymentId, String paymentUrl) {
        this.paymentMethod = method;
        this.stan = stan;
        this.pspTimestamp = pspTimestamp;
        this.paymentId = paymentId;
        this.paymentUrl = paymentUrl;
        this.updatedAt = Instant.now();
    }

    public void complete(PaymentTransactionStatus status, String globalTransactionId, Instant acquirerTimestamp) {
        this.status = status;
        this.globalTransactionId = globalTransactionId;
        this.acquirerTimestamp = acquirerTimestamp;
        this.updatedAt = Instant.now();
    }

    public void expire() {
        this.status = PaymentTransactionStatus.EXPIRED;
        this.updatedAt = Instant.now();
    }

    public void markCallbackDelivered() {
        this.callbackDeliveredAt = Instant.now();
    }

    public boolean isExpired(Instant now) {
        return now.isAfter(expiresAt);
    }

    /** The checkout window can lapse without a write ever flipping {@code status} to {@code EXPIRED}. */
    public PaymentTransactionStatus effectiveStatus(Instant now) {
        return status == PaymentTransactionStatus.PENDING && isExpired(now) ? PaymentTransactionStatus.EXPIRED : status;
    }

    public UUID getId() {
        return id;
    }

    public Merchant getMerchant() {
        return merchant;
    }

    public PaymentMethod getPaymentMethod() {
        return paymentMethod;
    }

    public String getMerchantOrderId() {
        return merchantOrderId;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public String getCurrency() {
        return currency;
    }

    public PaymentTransactionStatus getStatus() {
        return status;
    }

    public Instant getMerchantTimestamp() {
        return merchantTimestamp;
    }

    public String getCheckoutToken() {
        return checkoutToken;
    }

    public String getStan() {
        return stan;
    }

    public Instant getPspTimestamp() {
        return pspTimestamp;
    }

    public String getPaymentId() {
        return paymentId;
    }

    public String getPaymentUrl() {
        return paymentUrl;
    }

    public String getGlobalTransactionId() {
        return globalTransactionId;
    }

    public Instant getAcquirerTimestamp() {
        return acquirerTimestamp;
    }

    public Instant getCallbackDeliveredAt() {
        return callbackDeliveredAt;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
