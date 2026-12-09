package rs.sep.psp.identity;

import java.security.Principal;
import java.util.UUID;

public record PortalPrincipal(UUID id, String email, PortalRole role, UUID merchantId,
                              boolean mustChangePassword, long credentialVersion) implements Principal {

    public static PortalPrincipal from(PortalUser user) {
        UUID merchantId = user.getMerchant() == null ? null : user.getMerchant().getId();
        return new PortalPrincipal(user.getId(), user.getEmail(), user.getRole(), merchantId,
                user.isPasswordChangeRequired(), user.getCredentialVersion());
    }

    @Override
    public String getName() {
        return id.toString();
    }
}
