package rs.sep.psp.merchant;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import rs.sep.psp.identity.PortalPrincipal;
import rs.sep.psp.merchant.MerchantDashboardService.MerchantSummary;
import rs.sep.psp.merchant.MerchantIntegrationDtos.IntegrationResponse;
import rs.sep.psp.merchant.MerchantIntegrationDtos.IntegrationUrls;
import rs.sep.psp.merchant.MerchantIntegrationDtos.IssuedIntegration;

@RestController
@RequestMapping("/api/merchant")
class MerchantPortalController {

    private final MerchantDashboardService dashboard;
    private final MerchantIntegrationService integration;

    MerchantPortalController(MerchantDashboardService dashboard, MerchantIntegrationService integration) {
        this.dashboard = dashboard;
        this.integration = integration;
    }

    @GetMapping("/profile")
    MerchantSummary profile(@AuthenticationPrincipal PortalPrincipal principal) {
        return dashboard.profile(principal.merchantId());
    }

    @GetMapping("/integration")
    IntegrationResponse integration(@AuthenticationPrincipal PortalPrincipal principal) {
        return integration.status(principal.merchantId());
    }

    @PostMapping("/integration")
    @ResponseStatus(HttpStatus.CREATED)
    IssuedIntegration issueIntegration(@AuthenticationPrincipal PortalPrincipal principal,
                                       @Valid @RequestBody IntegrationUrls urls) {
        return integration.issue(principal, urls);
    }

    @PutMapping("/integration")
    IntegrationResponse updateIntegration(@AuthenticationPrincipal PortalPrincipal principal,
                                          @Valid @RequestBody IntegrationUrls urls) {
        return integration.configure(principal.merchantId(), urls);
    }
}
