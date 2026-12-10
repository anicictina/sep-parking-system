package rs.sep.bank.merchant;

import java.math.BigDecimal;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import rs.sep.bank.ledger.Account;
import rs.sep.bank.ledger.AccountRepository;
import rs.sep.bank.qr.Mod97;

/** Registers the PSP as a contracted merchant of this Acquirer bank (spec. "ovaj ID banka koristi za
 * identifikaciju ugovorenog trgovca"), from configuration shared with the PSP out of band. */
@Component
class PspMerchantBootstrap implements ApplicationRunner {

    private final BankMerchantRepository merchants;
    private final AccountRepository accounts;
    private final String merchantId;
    private final String hmacSecret;
    private final String payeeAccountNumber;
    private final String payeeName;

    PspMerchantBootstrap(BankMerchantRepository merchants, AccountRepository accounts,
                         @Value("${bank.psp.merchant-id}") String merchantId,
                         @Value("${bank.psp.hmac-secret}") String hmacSecret,
                         @Value("${bank.qr.payee-account}") String payeeAccountNumber,
                         @Value("${bank.qr.payee-name}") String payeeName) {
        this.merchants = merchants;
        this.accounts = accounts;
        this.merchantId = merchantId;
        this.hmacSecret = hmacSecret;
        this.payeeAccountNumber = payeeAccountNumber;
        this.payeeName = payeeName;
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
        var merchant = merchants.findByMerchantId(merchantId).orElseGet(() ->
                merchants.save(new BankMerchant(merchantId, hmacSecret, "PSP")));
        merchant.rotateSecret(hmacSecret);
        assignPayeeAccount(merchant);
    }

    /** Spec. "QR kod treba da sadrži ... broj računa primaoca (prodavca), naziv primaoca". */
    private void assignPayeeAccount(BankMerchant merchant) {
        if (payeeAccountNumber.isBlank() && payeeName.isBlank()) {
            return;
        }
        if (!Mod97.isValidAccountNumber(payeeAccountNumber)) {
            throw new IllegalStateException("BANK_QR_PAYEE_ACCOUNT must be an 18-digit account number with valid "
                    + "mod 97 control digits");
        }
        if (payeeName.isBlank() || payeeName.length() > 70) {
            throw new IllegalStateException("BANK_QR_PAYEE_NAME must have between 1 and 70 characters");
        }
        var account = accounts.findByAccountNumber(payeeAccountNumber).orElseGet(() ->
                accounts.save(new Account(payeeAccountNumber, payeeName, BigDecimal.ZERO.setScale(4), "RSD")));
        merchant.assignPayeeAccount(account);
    }
}
