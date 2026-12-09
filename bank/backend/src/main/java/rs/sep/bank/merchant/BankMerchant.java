package rs.sep.bank.merchant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** The PSP as known to the bank (spec. tabela 2: "MERCHANT_ID koji PSP dobije od Acquirer banke"). */
@Entity
@Table(name = "bank_merchants")
public class BankMerchant {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, unique = true, updatable = false, length = 80)
    private String merchantId;

    @Column(nullable = false, length = 255)
    private String hmacSecret;

    @Column(nullable = false, length = 160)
    private String displayName;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    protected BankMerchant() {
    }

    public BankMerchant(String merchantId, String hmacSecret, String displayName) {
        this.merchantId = merchantId;
        this.hmacSecret = hmacSecret;
        this.displayName = displayName;
        this.createdAt = Instant.now();
    }

    void rotateSecret(String hmacSecret) {
        this.hmacSecret = hmacSecret;
    }

    public UUID getId() {
        return id;
    }

    public String getMerchantId() {
        return merchantId;
    }

    public String getHmacSecret() {
        return hmacSecret;
    }

    public String getDisplayName() {
        return displayName;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
