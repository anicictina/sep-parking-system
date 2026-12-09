package rs.sep.psp.merchant;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rs.sep.psp.audit.AuditEventType;
import rs.sep.psp.audit.AuditOutcome;
import rs.sep.psp.audit.PortalAuditService;
import rs.sep.psp.identity.PortalPrincipal;
import rs.sep.psp.identity.PortalUser;
import rs.sep.psp.identity.PortalUserRepository;
import rs.sep.psp.merchant.MerchantRegistrationDtos.RegistrationRequest;
import rs.sep.psp.merchant.MerchantRegistrationDtos.RegistrationResponse;
import rs.sep.psp.payment.MerchantPaymentMethod;
import rs.sep.psp.payment.MerchantPaymentMethodRepository;
import rs.sep.psp.payment.PaymentMethod;
import rs.sep.psp.payment.PaymentMethodRepository;
import rs.sep.psp.web.PortalApiException;

@Service
class MerchantRegistrationService {

    private final MerchantRepository merchants;
    private final PortalUserRepository users;
    private final PaymentMethodRepository methods;
    private final MerchantPaymentMethodRepository subscriptions;
    private final PasswordEncoder passwords;
    private final PortalAuditService audit;
    private final SecureRandom random = new SecureRandom();

    MerchantRegistrationService(MerchantRepository merchants, PortalUserRepository users,
                                PaymentMethodRepository methods, MerchantPaymentMethodRepository subscriptions,
                                PasswordEncoder passwords, PortalAuditService audit) {
        this.merchants = merchants;
        this.users = users;
        this.methods = methods;
        this.subscriptions = subscriptions;
        this.passwords = passwords;
        this.audit = audit;
    }

    @Transactional
    public RegistrationResponse register(PortalPrincipal administrator, RegistrationRequest request) {
        String email = request.email().strip().toLowerCase(Locale.ROOT);
        if (users.existsByEmail(email)) {
            throw new PortalApiException(HttpStatus.CONFLICT, "email_in_use", "Email is already in use.");
        }

        var method = methods.findAllByOrderByCodeAsc().stream()
                .filter(PaymentMethod::isAvailable)
                .filter(candidate -> request.initialPaymentMethod() == null
                        || request.initialPaymentMethod() == candidate.getCode())
                .findFirst()
                .orElseThrow(() -> new PortalApiException(HttpStatus.BAD_REQUEST, "payment_method_unavailable",
                        "An available initial payment method is required."));

        byte[] passwordBytes = new byte[24];
        random.nextBytes(passwordBytes);
        String temporaryPassword = Base64.getUrlEncoder().withoutPadding().encodeToString(passwordBytes);

        var merchant = merchants.save(new Merchant(request.name().strip()));
        var user = users.save(PortalUser.registerMerchantUser(merchant, email, passwords.encode(temporaryPassword)));
        subscriptions.save(new MerchantPaymentMethod(merchant, method));
        audit.record(AuditEventType.MERCHANT_REGISTRATION, AuditOutcome.SUCCESS, administrator.id(), merchant.getId());
        return new RegistrationResponse(merchant.getId(), user.getId(), merchant.getName(), user.getEmail(),
                method.getCode(), temporaryPassword);
    }
}
