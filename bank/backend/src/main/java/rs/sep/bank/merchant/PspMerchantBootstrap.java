package rs.sep.bank.merchant;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Registers the PSP as a contracted merchant of this Acquirer bank (spec. "ovaj ID banka koristi za
 * identifikaciju ugovorenog trgovca"), from configuration shared with the PSP out of band. */
@Component
class PspMerchantBootstrap implements ApplicationRunner {

    private final BankMerchantRepository merchants;
    private final String merchantId;
    private final String hmacSecret;

    PspMerchantBootstrap(BankMerchantRepository merchants, @Value("${bank.psp.merchant-id}") String merchantId,
                         @Value("${bank.psp.hmac-secret}") String hmacSecret) {
        this.merchants = merchants;
        this.merchantId = merchantId;
        this.hmacSecret = hmacSecret;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (merchantId.isBlank() && hmacSecret.isBlank()) {
            return;
        }
        if (merchantId.isBlank() || hmacSecret.isBlank()) {
            throw new IllegalStateException("Configure both BANK_PSP_MERCHANT_ID and BANK_PSP_HMAC_SECRET");
        }
        merchants.findByMerchantId(merchantId).ifPresentOrElse(
                existing -> existing.rotateSecret(hmacSecret),
                () -> merchants.save(new BankMerchant(merchantId, hmacSecret, "PSP")));
    }
}
