package rs.sep.bank.mobile;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import rs.sep.bank.payment.QrPaymentService;
import rs.sep.bank.payment.QrPaymentService.QrHistoryItem;
import rs.sep.bank.payment.QrPaymentService.QrPaymentResult;
import rs.sep.bank.payment.QrPaymentService.QrPreview;
import rs.sep.bank.qr.Mod97;

/**
 * API of the customer's mobile banking app (spec. "Treba napraviti mobilnu aplikaciju banke kupca koja će da vrši
 * skeniranje"): several customers can sign in, and a scanned QR code is paid from the signed-in user's account.
 */
@RestController
@RequestMapping("/api/mobile")
class MobileController {

    private final MobileAuthService auth;
    private final QrPaymentService qrPayments;

    MobileController(MobileAuthService auth, QrPaymentService qrPayments) {
        this.auth = auth;
        this.qrPayments = qrPayments;
    }

    @PostMapping("/login")
    LoginResponse login(@Valid @RequestBody LoginRequest request) {
        var session = auth.login(request.username(), request.password());
        var user = session.user();
        return new LoginResponse(session.token(), session.expiresAt(), user.getUsername(), user.getFullName());
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void logout(@RequestHeader(HttpHeaders.AUTHORIZATION) String authorization) {
        auth.logout(authorization);
    }

    @GetMapping("/account")
    AccountView account(@RequestHeader(HttpHeaders.AUTHORIZATION) String authorization) {
        var user = auth.authenticate(authorization);
        var account = user.getAccount();
        return new AccountView(user.getUsername(), user.getFullName(), account.getAccountNumber(),
                Mod97.format(account.getAccountNumber()), account.getBalance(), account.getCurrency());
    }

    @GetMapping("/payments")
    List<QrHistoryItem> payments(@RequestHeader(HttpHeaders.AUTHORIZATION) String authorization) {
        return qrPayments.history(auth.authenticate(authorization).getAccount().getId());
    }

    /** Validates a scanned IPS QR code and shows what would be paid, before the user confirms. */
    @PostMapping("/qr/preview")
    QrPreview preview(@RequestHeader(HttpHeaders.AUTHORIZATION) String authorization,
                      @Valid @RequestBody QrRequest request) {
        return qrPayments.preview(auth.authenticate(authorization).getAccount().getId(), request.payload());
    }

    @PostMapping("/qr/pay")
    QrPaymentResult pay(@RequestHeader(HttpHeaders.AUTHORIZATION) String authorization,
                        @Valid @RequestBody QrRequest request) {
        return qrPayments.pay(auth.authenticate(authorization).getAccount().getId(), request.payload());
    }

    record LoginRequest(@NotBlank @Size(max = 64) String username, @NotBlank @Size(max = 128) String password) {

        @Override
        public String toString() {
            return "LoginRequest[username=" + username + ", password=redacted]";
        }
    }

    record LoginResponse(String token, Instant expiresAt, String username, String fullName) {
    }

    record AccountView(String username, String fullName, String accountNumber, String accountNumberFormatted,
                       BigDecimal balance, String currency) {
    }

    record QrRequest(@NotBlank @Size(max = 1024) String payload) {
    }
}
