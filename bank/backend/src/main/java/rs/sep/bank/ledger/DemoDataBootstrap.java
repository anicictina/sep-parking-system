package rs.sep.bank.ledger;

import java.math.BigDecimal;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Seeds a handful of well-known test cards so the card payment flow can be demonstrated end to end. */
@Component
class DemoDataBootstrap implements ApplicationRunner {

    private final AccountRepository accounts;
    private final CardRepository cards;

    DemoDataBootstrap(AccountRepository accounts, CardRepository cards) {
        this.accounts = accounts;
        this.cards = cards;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        seed("4111111111111111", CardBrand.VISA, "123", "Test kupac (Visa)", "100000.0000");
        seed("5500000000000004", CardBrand.MASTERCARD, "123", "Test kupac (Mastercard)", "100000.0000");
        seed("340000000000009", CardBrand.AMEX, "1234", "Test kupac (Amex)", "100000.0000");
        seed("4000000000000002", CardBrand.VISA, "123", "Test kupac bez sredstava", "1.0000");
    }

    private void seed(String pan, CardBrand brand, String cvv, String ownerName, String balance) {
        String panHash = Hashes.sha256Hex(pan);
        if (cards.existsByPanHash(panHash)) {
            return;
        }
        var account = accounts.save(new Account(ownerName, new BigDecimal(balance), "RSD"));
        cards.save(new Card(account, panHash, pan.substring(pan.length() - 4), brand, 12, 2030,
                Hashes.sha256Hex(cvv), "TEST USER"));
    }
}
