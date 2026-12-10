package rs.sep.bank.ledger;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** A cardholder's account at the (simulated) Acquirer/Issuer bank. */
@Entity
@Table(name = "accounts")
public class Account {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    /** 18-digit account number (bank code, account, mod 97 control digits); used by IPS QR payments. */
    @Column(unique = true, updatable = false, length = 18)
    private String accountNumber;

    @Column(nullable = false, length = 160)
    private String ownerName;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal balance;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    protected Account() {
    }

    public Account(String ownerName, BigDecimal balance, String currency) {
        this.ownerName = ownerName;
        this.balance = balance;
        this.currency = currency;
        this.createdAt = Instant.now();
    }

    public Account(String accountNumber, String ownerName, BigDecimal balance, String currency) {
        this(ownerName, balance, currency);
        this.accountNumber = accountNumber;
    }

    public boolean reserve(BigDecimal amount, String currency) {
        if (!this.currency.equals(currency) || balance.compareTo(amount) < 0) {
            return false;
        }
        balance = balance.subtract(amount);
        return true;
    }

    public boolean hasFunds(BigDecimal amount, String currency) {
        return this.currency.equals(currency) && balance.compareTo(amount) >= 0;
    }

    /** Credits the payee's account (IPS transfers settle immediately within this single bank). */
    public void credit(BigDecimal amount, String currency) {
        if (!this.currency.equals(currency) || amount.signum() <= 0) {
            throw new IllegalArgumentException("Credit must be a positive amount in the account currency.");
        }
        balance = balance.add(amount);
    }

    public UUID getId() {
        return id;
    }

    public String getAccountNumber() {
        return accountNumber;
    }

    public String getOwnerName() {
        return ownerName;
    }

    public BigDecimal getBalance() {
        return balance;
    }

    public String getCurrency() {
        return currency;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
