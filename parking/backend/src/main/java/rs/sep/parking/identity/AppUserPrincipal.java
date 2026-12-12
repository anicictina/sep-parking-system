package rs.sep.parking.identity;

import java.security.Principal;
import java.util.UUID;

public record AppUserPrincipal(UUID id, String email, long credentialVersion) implements Principal {

    public static AppUserPrincipal from(AppUser user) {
        return new AppUserPrincipal(user.getId(), user.getEmail(), user.getCredentialVersion());
    }

    @Override
    public String getName() {
        return id.toString();
    }
}
