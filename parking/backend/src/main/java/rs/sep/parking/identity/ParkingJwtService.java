package rs.sep.parking.identity;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import rs.sep.parking.identity.AuthDtos.TokenResponse;
import rs.sep.parking.identity.AuthDtos.UserResponse;

@Service
public class ParkingJwtService {

    public static final String AUDIENCE = "parking-app";
    private static final String CREDENTIAL_VERSION = "credential_version";

    private final JwtEncoder encoder;
    private final AppUserRepository users;
    private final String issuer;
    private final Duration lifetime;

    public ParkingJwtService(JwtEncoder encoder, AppUserRepository users,
                             @Value("${parking.jwt.issuer}") String issuer, @Value("${parking.jwt.ttl}") Duration lifetime) {
        if (issuer.isBlank() || lifetime.compareTo(Duration.ofMinutes(1)) < 0
                || lifetime.compareTo(Duration.ofHours(1)) > 0) {
            throw new IllegalArgumentException("Configure a JWT issuer and a TTL between 1 and 60 minutes");
        }
        this.encoder = encoder;
        this.users = users;
        this.issuer = issuer;
        this.lifetime = lifetime;
    }

    TokenResponse issue(AppUser user) {
        Instant now = Instant.now();
        var claims = JwtClaimsSet.builder()
                .issuer(issuer)
                .audience(List.of(AUDIENCE))
                .subject(user.getId().toString())
                .issuedAt(now)
                .expiresAt(now.plus(lifetime))
                .claim(CREDENTIAL_VERSION, user.getCredentialVersion())
                .build();
        var header = JwsHeader.with(MacAlgorithm.HS256).build();
        String token = encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new TokenResponse(token, "Bearer", lifetime.toSeconds(), UserResponse.from(user));
    }

    public AbstractAuthenticationToken authenticate(Jwt jwt) {
        UUID id;
        try {
            id = UUID.fromString(jwt.getSubject());
        } catch (IllegalArgumentException | NullPointerException exception) {
            throw invalidToken();
        }

        Object version = jwt.getClaims().get(CREDENTIAL_VERSION);
        var principal = users.findById(id)
                .filter(user -> user.getStatus() == AppUserStatus.ACTIVE)
                .filter(user -> version instanceof Number number && number.longValue() == user.getCredentialVersion())
                .map(AppUserPrincipal::from)
                .orElseThrow(ParkingJwtService::invalidToken);

        return UsernamePasswordAuthenticationToken.authenticated(principal, null,
                List.of(new SimpleGrantedAuthority("ROLE_USER")));
    }

    private static OAuth2AuthenticationException invalidToken() {
        return new OAuth2AuthenticationException(new OAuth2Error("invalid_token"));
    }
}
