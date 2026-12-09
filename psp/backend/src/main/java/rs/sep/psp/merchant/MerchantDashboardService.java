package rs.sep.psp.merchant;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rs.sep.psp.identity.PortalUserRepository;
import rs.sep.psp.identity.PortalUserStatus;
import rs.sep.psp.payment.MerchantPaymentMethodService;
import rs.sep.psp.payment.MerchantPaymentMethodService.PaymentMethodState;
import rs.sep.psp.web.PortalApiException;

@Service
class MerchantDashboardService {

    private final MerchantRepository merchants;
    private final PortalUserRepository users;
    private final MerchantPaymentMethodService methods;

    MerchantDashboardService(MerchantRepository merchants, PortalUserRepository users, MerchantPaymentMethodService methods) {
        this.merchants = merchants;
        this.users = users;
        this.methods = methods;
    }

    @Transactional(readOnly = true)
    public List<MerchantSummary> list() {
        return merchants.findAllByOrderByNameAscIdAsc().stream().map(MerchantSummary::from).toList();
    }

    @Transactional(readOnly = true)
    public MerchantDetails details(UUID merchantId) {
        var merchant = profile(merchantId);
        var representatives = users.findByMerchantIdOrderByEmailAsc(merchantId).stream()
                .map(user -> new Representative(user.getId(), user.getEmail(), user.getStatus(),
                        user.isPasswordChangeRequired(), user.getCreatedAt()))
                .toList();
        var activeMethods = methods.catalog(merchantId).stream().filter(PaymentMethodState::active).toList();
        return new MerchantDetails(merchant, representatives, activeMethods);
    }

    @Transactional(readOnly = true)
    public MerchantSummary profile(UUID merchantId) {
        return merchants.findById(merchantId).map(MerchantSummary::from).orElseThrow(() ->
                new PortalApiException(HttpStatus.NOT_FOUND, "merchant_not_found", "Merchant was not found."));
    }

    record MerchantSummary(UUID id, String name, Instant createdAt) {
        static MerchantSummary from(Merchant merchant) {
            return new MerchantSummary(merchant.getId(), merchant.getName(), merchant.getCreatedAt());
        }
    }

    record Representative(UUID id, String email, PortalUserStatus status, boolean mustChangePassword, Instant createdAt) {
    }

    record MerchantDetails(MerchantSummary merchant, List<Representative> representatives,
                           List<PaymentMethodState> activePaymentMethods) {
    }
}
