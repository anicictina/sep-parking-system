package rs.sep.parking.identity;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public final class AuthDtos {

    private AuthDtos() {
    }

    public record RegisterRequest(
            @NotBlank @Email @Size(max = 254) String email,
            @NotBlank @Size(min = PasswordPolicy.MIN_LENGTH, max = PasswordPolicy.MAX_UTF8_BYTES) String password) {

        @Override
        public String toString() {
            return "RegisterRequest[redacted]";
        }
    }

    public record LoginRequest(
            @NotBlank @Email @Size(max = 254) String email,
            @NotBlank @Size(max = PasswordPolicy.MAX_UTF8_BYTES) String password) {

        @Override
        public String toString() {
            return "LoginRequest[redacted]";
        }
    }

    public record UserResponse(UUID id, String email, int notifyMinutesBeforeExpiry) {

        static UserResponse from(AppUser user) {
            return new UserResponse(user.getId(), user.getEmail(), user.getNotifyMinutesBeforeExpiry());
        }
    }

    /** Spec: "dobijanje obaveštenja određeno vreme pre isteka parkinga (podrazumevano vreme je 5 min)" -
     * korisnik menja ovo podrazumevano vreme iz profila. */
    public record UpdateNotifyPreferenceRequest(@NotNull @Min(1) @Max(60) Integer notifyMinutesBeforeExpiry) {
    }

    public record TokenResponse(String accessToken, String tokenType, long expiresIn, UserResponse user) {

        @Override
        public String toString() {
            return "TokenResponse[redacted]";
        }
    }
}
