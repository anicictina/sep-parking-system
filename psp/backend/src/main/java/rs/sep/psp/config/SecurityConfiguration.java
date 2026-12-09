package rs.sep.psp.config;

import jakarta.servlet.DispatcherType;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import rs.sep.psp.identity.PortalJwtService;

@Configuration(proxyBeanMethods = false)
class SecurityConfiguration {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, PortalJwtService jwt,
                                            SecurityErrorHandler errors) throws Exception {
        return http
                .cors(Customizer.withDefaults())
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .requestCache(AbstractHttpConfigurer::disable)
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(errors::unauthenticated)
                        .accessDeniedHandler(errors::denied))
                .oauth2ResourceServer(resource -> resource
                        .authenticationEntryPoint(errors::unauthenticated)
                        .jwt(tokens -> tokens.jwtAuthenticationConverter(jwt::authenticate)))
                .authorizeHttpRequests(requests -> requests
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers(HttpMethod.GET, "/actuator/health").permitAll()
                        .requestMatchers(HttpMethod.GET, "/checkout/**").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/payments").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/payments/*").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/checkout/*").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/checkout/*/method").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/acquirer/return/*").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/acquirer/notifications").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/auth/login").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/auth/me").authenticated()
                        .requestMatchers(HttpMethod.POST, "/api/auth/change-password")
                        .hasAuthority(PortalJwtService.PASSWORD_CHANGE_REQUIRED)
                        .requestMatchers(HttpMethod.POST, "/api/admin/merchants").hasRole("SUPER_ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/admin/merchants", "/api/admin/merchants/{merchantId}")
                        .hasRole("SUPER_ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/merchant/profile", "/api/merchant/payment-methods",
                                "/api/merchant/payment-methods/catalog", "/api/merchant/integration").hasRole("MERCHANT")
                        .requestMatchers(HttpMethod.PUT, "/api/merchant/payment-methods/{code}",
                                "/api/merchant/integration").hasRole("MERCHANT")
                        .requestMatchers(HttpMethod.POST, "/api/merchant/integration").hasRole("MERCHANT")
                        .anyRequest().denyAll())
                .build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    @Bean
    UrlBasedCorsConfigurationSource corsConfigurationSource(@Value("${psp.cors.origin}") String origin) {
        if (origin.isBlank() || origin.contains("*")) {
            throw new IllegalArgumentException("Configure one explicit PSP_CORS_ORIGIN");
        }
        var cors = new CorsConfiguration();
        cors.setAllowedOrigins(List.of(origin));
        cors.setAllowedMethods(List.of("GET", "POST", "PUT", "OPTIONS"));
        cors.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        cors.setAllowCredentials(false);
        var source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", cors);
        return source;
    }
}
