package rs.sep.bank.ledger;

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
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.UUID;

/**
 * A cardholder's card. Only the PAN hash, last 4 digits and a CVV hash are kept — never the plaintext
 * PAN or CVV (spec. "zaštita podataka o platnim karticama i zabrana nepotrebnog čuvanja osetljivih
 * autentifikacionih podataka").
 */
@Entity
@Table(name = "cards")
public class Card {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "account_id", nullable = false, updatable = false)
    private Account account;

    @Column(nullable = false, unique = true, updatable = false, length = 64)
    private String panHash;

    @Column(nullable = false, updatable = false, length = 4)
    private String panLast4;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 16)
    private CardBrand brand;

    @Column(nullable = false, updatable = false)
    private short expiryMonth;

    @Column(nullable = false, updatable = false)
    private short expiryYear;

    @Column(nullable = false, updatable = false, length = 64)
    private String cvvHash;

    @Column(nullable = false, updatable = false, length = 26)
    private String holderName;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    protected Card() {
    }

    public Card(Account account, String panHash, String panLast4, CardBrand brand, int expiryMonth, int expiryYear,
               String cvvHash, String holderName) {
        this.account = account;
        this.panHash = panHash;
        this.panLast4 = panLast4;
        this.brand = brand;
        this.expiryMonth = (short) expiryMonth;
        this.expiryYear = (short) expiryYear;
        this.cvvHash = cvvHash;
        this.holderName = holderName;
        this.createdAt = Instant.now();
    }

    /** Spec. korak 5: "ispravan kupac na osnovu validacije PAN-a, datuma i kontrolnog broja kartice" —
     * the holder name is collected on the form but is not part of the authorization decision. */
    public boolean matches(int expiryMonth, int expiryYear, String cvvHash) {
        return this.expiryMonth == expiryMonth && this.expiryYear == expiryYear
                && MessageDigest.isEqual(this.cvvHash.getBytes(StandardCharsets.US_ASCII),
                        cvvHash.getBytes(StandardCharsets.US_ASCII));
    }

    public UUID getId() {
        return id;
    }

    public Account getAccount() {
        return account;
    }

    public String getPanLast4() {
        return panLast4;
    }

    public CardBrand getBrand() {
        return brand;
    }
}
