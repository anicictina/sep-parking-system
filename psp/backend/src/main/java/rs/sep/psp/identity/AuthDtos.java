package rs.sep.psp.identity;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public final class AuthDtos {

    private AuthDtos() {
    }

    public record LoginRequest(
            @NotBlank @Email @Size(max = 254) String email,
            @NotBlank @Size(max = 72) String password) {

        @Override
        public String toString() {
            return "LoginRequest[redacted]";
        }
    }

    public record ChangePasswordRequest(
            @NotBlank @Size(max = 72) String currentPassword,
            @NotBlank @Size(min = 15, max = 72) String newPassword) {

        @Override
        public String toString() {
            return "ChangePasswordRequest[redacted]";
        }
    }

    public record UserResponse(UUID id, String email, String role, UUID merchantId, boolean mustChangePassword) {

        static UserResponse from(PortalPrincipal principal) {
            return new UserResponse(principal.id(), principal.email(), principal.role().apiName(),
                    principal.merchantId(), principal.mustChangePassword());
        }
    }

    public record TokenResponse(String accessToken, String tokenType, long expiresIn, UserResponse user) {

        @Override
        public String toString() {
            return "TokenResponse[redacted]";
        }
    }
}
