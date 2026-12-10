package rs.sep.bank.mobile;

import java.math.BigDecimal;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import rs.sep.bank.ledger.Account;
import rs.sep.bank.ledger.AccountRepository;
import rs.sep.bank.qr.Mod97;

/** Seeds demo customers of the mobile banking app, each with their own RSD account (like the demo cards). */
@Component
class MobileDemoUsersBootstrap implements ApplicationRunner {

    private final BankUserRepository users;
    private final AccountRepository accounts;
    private final PasswordEncoder passwords;
    private final String bankCode;

    MobileDemoUsersBootstrap(BankUserRepository users, AccountRepository accounts, PasswordEncoder passwords,
                             @Value("${bank.code}") String bankCode) {
        this.users = users;
        this.accounts = accounts;
        this.passwords = passwords;
        this.bankCode = bankCode;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        seed("ana", "Ana-Kupac-2026", "Ana Anić", 101, "50000.0000");
        seed("marko", "Marko-Kupac-2026", "Marko Marković", 102, "100000.0000");
        seed("petar", "Petar-Kupac-2026", "Petar Petrović", 103, "10.0000");
    }

    private void seed(String username, String password, String fullName, long accountSequence, String balance) {
        if (users.existsByUsername(username)) {
            return;
        }
        String accountNumber = Mod97.accountNumber(bankCode, accountSequence);
        var account = accounts.findByAccountNumber(accountNumber).orElseGet(() ->
                accounts.save(new Account(accountNumber, fullName, new BigDecimal(balance), "RSD")));
        users.save(new BankUser(username, passwords.encode(password), fullName, account));
    }
}
