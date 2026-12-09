package rs.sep.bank.payment;

import jakarta.persistence.Column;
import jakarta.persistence.EnumType;
import jakarta.persistence.Entity;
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
import rs.sep.bank.ledger.Card;
import rs.sep.bank.ledger.CardBrand;
import rs.sep.bank.merchant.BankMerchant;

/** The bank's own view of spec. korak 2–6: one PAYMENT_URL/PAYMENT_ID bound to exactly one transaction. */
@Entity
@Table(name = "payment_requests")
public class PaymentRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "bank_merchant_id", nullable = false, updatable = false)
    private BankMerchant bankMerchant;

    @Column(nullable = false, updatable = false, unique = true, length = 40)
    private String stan;

    @Column(nullable = false, updatable = false)
    private Instant pspTimestamp;

    @Column(nullable = false, updatable = false, unique = true, length = 64)
    private String paymentId;

    @Column(nullable = false, updatable = false, precision = 19, scale = 4)
    private BigDecimal amount;

    @Column(nullable = false, updatable = false, length = 3)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private PaymentRequestStatus status;

    @Column(nullable = false)
    private boolean attemptUsed;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "card_id")
    private Card card;

    @Column(length = 4)
    private String cardLast4;

    @Enumerated(EnumType.STRING)
    @Column(length = 16)
    private CardBrand cardBrand;

    private UUID globalTransactionId;

    private Instant acquirerTimestamp;

    @Column(nullable = false)
    private Instant expiresAt;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    protected PaymentRequest() {
    }

    public PaymentRequest(BankMerchant bankMerchant, String stan, Instant pspTimestamp, String paymentId,
                          BigDecimal amount, String currency, Instant expiresAt) {
        this.bankMerchant = bankMerchant;
        this.stan = stan;
        this.pspTimestamp = pspTimestamp;
        this.paymentId = paymentId;
        this.amount = amount;
        this.currency = currency;
        this.status = PaymentRequestStatus.PENDING;
        this.attemptUsed = false;
        this.expiresAt = expiresAt;
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    public boolean isExpired(Instant now) {
        return now.isAfter(expiresAt);
    }

    public PaymentRequestStatus effectiveStatus(Instant now) {
        return status == PaymentRequestStatus.PENDING && isExpired(now) ? PaymentRequestStatus.EXPIRED : status;
    }

    /** Spec. 4d: one form, one payment attempt. Returns false if an attempt was already made. */
    boolean tryConsumeAttempt() {
        if (attemptUsed) {
            return false;
        }
        attemptUsed = true;
        updatedAt = Instant.now();
        return true;
    }

    void succeed(Card card, UUID globalTransactionId, Instant acquirerTimestamp) {
        this.status = PaymentRequestStatus.SUCCEEDED;
        this.card = card;
        this.cardLast4 = card.getPanLast4();
        this.cardBrand = card.getBrand();
        this.globalTransactionId = globalTransactionId;
        this.acquirerTimestamp = acquirerTimestamp;
        this.updatedAt = Instant.now();
    }

    void fail(String cardLast4, CardBrand cardBrand, UUID globalTransactionId, Instant acquirerTimestamp) {
        this.status = PaymentRequestStatus.FAILED;
        this.cardLast4 = cardLast4;
        this.cardBrand = cardBrand;
        this.globalTransactionId = globalTransactionId;
        this.acquirerTimestamp = acquirerTimestamp;
        this.updatedAt = Instant.now();
    }

    void expire() {
        this.status = PaymentRequestStatus.EXPIRED;
        this.updatedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public BankMerchant getBankMerchant() {
        return bankMerchant;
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

    public BigDecimal getAmount() {
        return amount;
    }

    public String getCurrency() {
        return currency;
    }

    public PaymentRequestStatus getStatus() {
        return status;
    }

    public boolean isAttemptUsed() {
        return attemptUsed;
    }

    public UUID getGlobalTransactionId() {
        return globalTransactionId;
    }

    public Instant getAcquirerTimestamp() {
        return acquirerTimestamp;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
