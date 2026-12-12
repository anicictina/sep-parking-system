package rs.sep.parking.session;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Jedna platna transakcija prema PSP-u, vezana za parking sesiju (spec: "Produzenje parkinga predstavlja
 * novu kupovinu i novu platnu transakciju, ali mora biti povezano sa postojecom parking sesijom" - EXTENSION
 * tip je rezervisan za tu KO fazu; KT1 kreira samo INITIAL). */
@Entity
@Table(name = "session_payments")
public class SessionPayment {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "session_id", nullable = false)
    private UUID sessionId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private SessionPaymentType type;

    @Column(name = "merchant_order_id", nullable = false, unique = true, length = 128)
    private String merchantOrderId;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal amount;

    @Column(nullable = false, length = 3)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private SessionPaymentStatus status;

    @Column(name = "global_transaction_id", length = 128)
    private String globalTransactionId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected SessionPayment() {
    }

    private SessionPayment(UUID sessionId, SessionPaymentType type, String merchantOrderId, BigDecimal amount,
                           String currency, Instant now) {
        this.sessionId = sessionId;
        this.type = type;
        this.merchantOrderId = merchantOrderId;
        this.amount = amount;
        this.currency = currency;
        this.status = SessionPaymentStatus.PENDING;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public static SessionPayment initial(UUID sessionId, String merchantOrderId, BigDecimal amount, String currency,
                                         Instant now) {
        return new SessionPayment(sessionId, SessionPaymentType.INITIAL, merchantOrderId, amount, currency, now);
    }

    /** Upisuje konacan status dobijen direktno od PSP-a (nikad iz neproverenog callback tela - vidi
     * SessionService). Bez efekta ako je transakcija vec zavrsena (idempotentnost). */
    public void applyFinalStatus(SessionPaymentStatus newStatus, String globalTransactionId, Instant now) {
        if (status != SessionPaymentStatus.PENDING) {
            return;
        }
        this.status = newStatus;
        this.globalTransactionId = globalTransactionId;
        this.updatedAt = now;
    }

    public UUID getId() {
        return id;
    }

    public UUID getSessionId() {
        return sessionId;
    }

    public SessionPaymentType getType() {
        return type;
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

    public SessionPaymentStatus getStatus() {
        return status;
    }

    public String getGlobalTransactionId() {
        return globalTransactionId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
