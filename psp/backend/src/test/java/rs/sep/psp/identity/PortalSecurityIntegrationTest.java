package rs.sep.psp.identity;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=${PSP_TEST_DB_URL:jdbc:postgresql://127.0.0.1:5433/psp_test}",
        "spring.datasource.username=${PSP_TEST_DB_USER:psp}",
        "spring.datasource.password=${PSP_TEST_DB_PASSWORD}",
        "psp.jwt.issuer=https://psp.test",
        "psp.jwt.ttl=15m",
        "psp.cors.origin=http://localhost:4200",
        "psp.scheduling.enabled=false"
})
class PortalSecurityIntegrationTest {

    private static final String ISSUER = "https://psp.test";
    private static final String ADMIN_EMAIL = "admin-" + UUID.randomUUID() + "@example.test";
    private static final String ADMIN_PASSWORD = UUID.randomUUID().toString();
    private static final String TEST_SCHEMA = "psp_security_" + UUID.randomUUID().toString().replace("-", "");
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    @DynamicPropertySource
    static void credentials(DynamicPropertyRegistry registry) {
        byte[] key = new byte[32];
        new SecureRandom().nextBytes(key);
        String secret = Base64.getEncoder().encodeToString(key);
        registry.add("psp.jwt.secret", () -> secret);
        registry.add("psp.bootstrap.email", () -> ADMIN_EMAIL);
        registry.add("psp.bootstrap.password", () -> ADMIN_PASSWORD);
        registry.add("spring.flyway.schemas", () -> TEST_SCHEMA);
        registry.add("spring.jpa.properties.hibernate.default_schema", () -> TEST_SCHEMA);
        registry.add("spring.datasource.hikari.connection-init-sql", () -> "SET search_path TO " + TEST_SCHEMA);
    }

    @AfterAll
    static void cleanUp(@Autowired JdbcTemplate database) {
        HTTP.close();
        database.execute("DROP SCHEMA IF EXISTS " + TEST_SCHEMA + " CASCADE");
    }

    @LocalServerPort
    int port;

    @Autowired
    ObjectMapper json;

    @Autowired
    JwtEncoder encoder;

    @Autowired
    PortalUserRepository users;

    @Autowired
    SuperAdminBootstrap bootstrap;

    @Autowired
    JdbcTemplate database;

    @Test
    void bootstrapsAdminOnlyOnceAndAuthenticatesWithEmailAndPassword() throws Exception {
        var admin = users.findByEmail(ADMIN_EMAIL).orElseThrow();
        bootstrap.run(new DefaultApplicationArguments());
        assertThat(users.findByEmail(ADMIN_EMAIL).orElseThrow().getId()).isEqualTo(admin.getId());
        assertThat(admin.getPasswordHash().startsWith("{bcrypt}")).isTrue();
        assertThat(admin.getPasswordHash().equals(ADMIN_PASSWORD)).isFalse();

        long auditBefore = auditCount("LOGIN", "SUCCESS");
        var login = login(ADMIN_EMAIL.toUpperCase(Locale.ROOT), ADMIN_PASSWORD);
        assertThat(login.statusCode()).isEqualTo(200);
        var result = body(login);
        assertThat(result.path("tokenType").asText()).isEqualTo("Bearer");
        assertThat(result.path("expiresIn").asLong()).isEqualTo(900);
        assertThat(result.path("user").path("role").asText()).isEqualTo("SUPER_ADMIN");
        var me = get("/api/auth/me", result.path("accessToken").asText());
        assertThat(me.statusCode()).isEqualTo(200);
        assertThat(body(me).path("email").asText()).isEqualTo(ADMIN_EMAIL);
        assertThat(body(me).has("passwordHash")).isFalse();
        assertThat(auditCount("LOGIN", "SUCCESS")).isEqualTo(auditBefore + 1);
    }

    @Test
    void rejectsWrongCredentialsAndDisabledAccounts() throws Exception {
        var registered = register("CARD");
        var valid = login(registered.email(), registered.temporaryPassword());
        assertThat(valid.statusCode()).isEqualTo(200);
        String previousToken = body(valid).path("accessToken").asText();
        database.update("UPDATE portal_users SET status = 'DISABLED' WHERE email = ?", registered.email());

        long auditBefore = auditCount("LOGIN", "FAILURE");
        var wrong = login(ADMIN_EMAIL, UUID.randomUUID().toString());
        var unknown = login(freshEmail(), UUID.randomUUID().toString());
        var disabled = login(registered.email(), registered.temporaryPassword());
        assertThat(wrong.statusCode()).isEqualTo(401);
        assertThat(unknown.statusCode()).isEqualTo(401);
        assertThat(disabled.statusCode()).isEqualTo(401);
        assertThat(body(wrong)).isEqualTo(body(unknown)).isEqualTo(body(disabled));
        assertThat(body(wrong).path("code").asText()).isEqualTo("invalid_credentials");
        assertThat(auditCount("LOGIN", "FAILURE")).isEqualTo(auditBefore + 3);
        assertThat(get("/api/auth/me", previousToken).statusCode()).isEqualTo(401);
    }

    @Test
    void rejectsMissingMalformedTamperedAndExpiredTokens() throws Exception {
        var valid = adminToken();
        String[] sections = valid.split("\\.");
        String signature = sections[2];
        String tampered = sections[0] + "." + sections[1] + "."
                + (signature.charAt(0) == 'A' ? 'B' : 'A') + signature.substring(1);
        Instant now = Instant.now();
        var claims = JwtClaimsSet.builder().issuer(ISSUER).audience(List.of(PortalJwtService.AUDIENCE))
                .subject(users.findByEmail(ADMIN_EMAIL).orElseThrow().getId().toString())
                .issuedAt(now.minusSeconds(120)).expiresAt(now.minusSeconds(60))
                .claim("credential_version", 0L).build();
        var header = JwsHeader.with(MacAlgorithm.HS256).build();
        String expired = encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();

        long auditBefore = auditCount("ACCESS_DENIED", "DENIED");
        assertUnauthorized(get("/api/auth/me", null));
        assertUnauthorized(get("/api/auth/me", "invalid-token"));
        assertUnauthorized(get("/api/auth/me", tampered));
        assertUnauthorized(get("/api/auth/me", expired));
        assertUnauthorized(post("/api/admin/merchants", null, Map.of("name", "Blocked", "email", freshEmail())));
        assertThat(auditCount("ACCESS_DENIED", "DENIED")).isEqualTo(auditBefore + 5);
    }

    @Test
    void registersMerchantWithAvailableMethodAndStoresOnlyPasswordHash() throws Exception {
        long auditBefore = auditCount("MERCHANT_REGISTRATION", "SUCCESS");
        var merchant = register("QR");
        var user = users.findByEmail(merchant.email()).orElseThrow();
        assertThat(user.getMerchant().getId()).isEqualTo(merchant.id());
        assertThat(user.getRole()).isEqualTo(PortalRole.MERCHANT_USER);
        assertThat(user.isPasswordChangeRequired()).isTrue();
        assertThat(user.getPasswordHash().startsWith("{bcrypt}")).isTrue();
        assertThat(user.getPasswordHash().equals(merchant.temporaryPassword())).isFalse();
        assertThat(database.queryForObject("""
                SELECT p.code FROM merchant_payment_methods m JOIN payment_methods p ON p.id = m.payment_method_id
                WHERE m.merchant_id = ? AND m.active AND p.available
                """, String.class, merchant.id())).isEqualTo("QR");
        assertThat(auditCount("MERCHANT_REGISTRATION", "SUCCESS")).isEqualTo(auditBefore + 1);
    }

    @Test
    void rejectsDuplicateEmailAndInvalidRegistrationWithoutCreatingMerchant() throws Exception {
        var registered = register("CARD");
        String admin = adminToken();
        long merchantsBefore = merchantCount();
        var duplicate = post("/api/admin/merchants", admin, Map.of(
                "name", "Duplicate", "email", registered.email().toUpperCase(Locale.ROOT)));
        assertThat(duplicate.statusCode()).isEqualTo(409);
        assertThat(body(duplicate).path("code").asText()).isEqualTo("email_in_use");
        var invalid = post("/api/admin/merchants", admin, Map.of("name", " ", "email", "invalid"));
        assertThat(invalid.statusCode()).isEqualTo(400);
        var unavailable = post("/api/admin/merchants", admin, Map.of(
                "name", "Unavailable", "email", freshEmail(), "initialPaymentMethod", "PAYPAL"));
        assertThat(unavailable.statusCode()).isEqualTo(400);
        assertThat(body(unavailable).path("code").asText()).isEqualTo("payment_method_unavailable");
        assertThat(merchantCount()).isEqualTo(merchantsBefore);
    }

    @Test
    void concurrentRegistrationWithSameEmailCreatesOnlyOneMerchant() throws Exception {
        String admin = adminToken();
        String email = freshEmail();
        long merchantsBefore = merchantCount();
        var first = HTTP.sendAsync(postRequest("/api/admin/merchants", admin,
                Map.of("name", "Parallel A", "email", email)), HttpResponse.BodyHandlers.ofString());
        var second = HTTP.sendAsync(postRequest("/api/admin/merchants", admin,
                Map.of("name", "Parallel B", "email", email)), HttpResponse.BodyHandlers.ofString());
        assertThat(List.of(first.get(15, TimeUnit.SECONDS).statusCode(), second.get(15, TimeUnit.SECONDS).statusCode()))
                .containsExactlyInAnyOrder(201, 409);
        assertThat(merchantCount()).isEqualTo(merchantsBefore + 1);
    }

    @Test
    void restrictsFirstLoginAndRevokesTemporaryTokensAfterPasswordChange() throws Exception {
        var merchant = register("QR");
        var limitedLogin = login(merchant.email(), merchant.temporaryPassword());
        assertThat(limitedLogin.statusCode()).isEqualTo(200);
        var limitedBody = body(limitedLogin);
        String limited = limitedBody.path("accessToken").asText();
        assertThat(limitedBody.path("user").path("mustChangePassword").asBoolean()).isTrue();
        assertThat(get("/api/auth/me", limited).statusCode()).isEqualTo(200);

        var blocked = get("/api/merchant/payment-methods", limited);
        assertThat(blocked.statusCode()).isEqualTo(403);
        assertThat(body(blocked).path("code").asText()).isEqualTo("password_change_required");
        var reused = changePassword(limited, merchant.temporaryPassword(), merchant.temporaryPassword());
        assertThat(reused.statusCode()).isEqualTo(400);
        assertThat(body(reused).path("code").asText()).isEqualTo("invalid_new_password");
        assertThat(changePassword(limited, merchant.temporaryPassword(), "short").statusCode()).isEqualTo(400);

        long auditBefore = auditCount("PASSWORD_CHANGE", "SUCCESS");
        String newPassword = UUID.randomUUID().toString();
        var changed = changePassword(limited, merchant.temporaryPassword(), newPassword);
        assertThat(changed.statusCode()).isEqualTo(200);
        assertThat(body(changed).path("user").path("mustChangePassword").asBoolean()).isFalse();
        assertThat(auditCount("PASSWORD_CHANGE", "SUCCESS")).isEqualTo(auditBefore + 1);

        String token = body(changed).path("accessToken").asText();
        assertThat(get("/api/merchant/payment-methods", token).statusCode()).isEqualTo(200);
        assertUnauthorized(get("/api/auth/me", limited));
        assertUnauthorized(get("/api/merchant/payment-methods", limited));
        assertThat(login(merchant.email(), merchant.temporaryPassword()).statusCode()).isEqualTo(401);
        assertThat(login(merchant.email(), newPassword).statusCode()).isEqualTo(200);
    }

    @Test
    void merchantCannotRegisterMerchantsOrSelectAnotherMerchantsData() throws Exception {
        var own = register("CARD");
        var other = register("QR");
        var response = login(own.email(), own.temporaryPassword());
        var changed = changePassword(body(response).path("accessToken").asText(),
                own.temporaryPassword(), UUID.randomUUID().toString());
        String token = body(changed).path("accessToken").asText();
        var admin = post("/api/admin/merchants", token, Map.of("name", "Forbidden", "email", freshEmail()));
        assertThat(admin.statusCode()).isEqualTo(403);
        assertThat(body(admin).path("code").asText()).isEqualTo("access_denied");
        var methods = get("/api/merchant/payment-methods?merchantId=" + other.id(), token);
        assertThat(methods.statusCode()).isEqualTo(200);
        assertThat(body(methods).size()).isEqualTo(1);
        assertThat(body(methods).get(0).path("code").asText()).isEqualTo("CARD");
    }

    @Test
    void allowsOnlyTheConfiguredAngularOrigin() throws Exception {
        var allowed = preflight("http://localhost:4200");
        assertThat(allowed.statusCode()).isEqualTo(200);
        assertThat(allowed.headers().firstValue("Access-Control-Allow-Origin")).contains("http://localhost:4200");
        assertThat(allowed.headers().firstValue("Access-Control-Allow-Credentials")).isEmpty();
        assertThat(preflight("https://other.example.test").statusCode()).isEqualTo(403);
    }

    @Test
    void administratorCanListAndInspectMerchantsWithoutCredentials() throws Exception {
        var merchant = register("QR");
        String admin = adminToken();
        var list = get("/api/admin/merchants", admin);
        assertThat(list.statusCode()).isEqualTo(200);
        assertThat(list.body().contains(merchant.id().toString())).isTrue();
        var detail = get("/api/admin/merchants/" + merchant.id(), admin);
        assertThat(detail.statusCode()).isEqualTo(200);
        var representative = body(detail).path("representatives").get(0);
        assertThat(representative.path("email").asText()).isEqualTo(merchant.email());
        assertThat(representative.path("mustChangePassword").asBoolean()).isTrue();
        assertThat(representative.has("passwordHash")).isFalse();
        assertThat(body(detail).path("activePaymentMethods").get(0).path("code").asText()).isEqualTo("QR");
        assertThat(get("/api/admin/merchants/" + UUID.randomUUID(), admin).statusCode()).isEqualTo(404);
        assertThat(get("/api/admin/merchants/not-a-uuid", admin).statusCode()).isEqualTo(400);
        assertThat(get("/api/admin/merchants", merchantToken(merchant)).statusCode()).isEqualTo(403);
    }

    @Test
    void merchantSeesOwnProfileAndCatalogWithThreeDistinctSubscriptionStates() throws Exception {
        var own = register("CARD");
        var other = register("QR");
        String token = merchantToken(own);
        var profile = get("/api/merchant/profile?merchantId=" + other.id(), token);
        assertThat(profile.statusCode()).isEqualTo(200);
        assertThat(body(profile).path("id").asText()).isEqualTo(own.id().toString());
        assertThat(get("/api/admin/merchants/" + other.id(), token).statusCode()).isEqualTo(403);
        var catalog = get("/api/merchant/payment-methods/catalog?merchantId=" + other.id(), token);
        assertThat(catalog.statusCode()).isEqualTo(200);
        assertThat(body(catalog).size()).isEqualTo(4);
        assertThat(methodState(catalog, "CARD").path("active").asBoolean()).isTrue();
        assertThat(methodState(catalog, "QR").path("subscribed").asBoolean()).isFalse();
        assertThat(methodState(catalog, "PAYPAL").path("available").asBoolean()).isFalse();
        assertThat(methodState(catalog, "CRYPTO").path("available").asBoolean()).isFalse();
        assertThat(updateMethod(token, "QR", true).statusCode()).isEqualTo(200);
        assertThat(updateMethod(token, "QR", false).statusCode()).isEqualTo(200);
        var updated = get("/api/merchant/payment-methods/catalog", token);
        assertThat(methodState(updated, "QR").path("subscribed").asBoolean()).isTrue();
        assertThat(methodState(updated, "QR").path("active").asBoolean()).isFalse();
    }

    @Test
    void methodChangesAreIdempotentAuditedAndProtectLastAvailableMethod() throws Exception {
        var merchant = register("CARD");
        String token = merchantToken(merchant);
        long auditBefore = auditCount("PAYMENT_METHOD_CHANGE", "SUCCESS");
        var last = updateMethod(token, "CARD", false);
        assertThat(last.statusCode()).isEqualTo(409);
        assertThat(body(last).path("code").asText()).isEqualTo("last_available_method");
        var unavailable = updateMethod(token, "PAYPAL", true);
        assertThat(unavailable.statusCode()).isEqualTo(409);
        assertThat(body(unavailable).path("code").asText()).isEqualTo("payment_method_unavailable");
        assertThat(updateMethod(token, "QR", false).statusCode()).isEqualTo(404);
        assertThat(put("/api/merchant/payment-methods/QR", token, Map.of()).statusCode()).isEqualTo(400);
        assertThat(updateMethod(token, "QR", true).statusCode()).isEqualTo(200);
        assertThat(updateMethod(token, "QR", true).statusCode()).isEqualTo(200);
        assertThat(updateMethod(token, "CARD", false).statusCode()).isEqualTo(200);
        assertThat(updateMethod(token, "CARD", false).statusCode()).isEqualTo(200);
        assertThat(updateMethod(token, "CARD", true).statusCode()).isEqualTo(200);
        assertThat(auditCount("PAYMENT_METHOD_CHANGE", "SUCCESS")).isEqualTo(auditBefore + 3);
        assertThat(database.queryForObject("SELECT count(*) FROM merchant_payment_methods WHERE merchant_id = ?",
                Long.class, merchant.id())).isEqualTo(2L);
    }

    @Test
    void concurrentDeactivationsLeaveOneAvailableMethod() throws Exception {
        var merchant = register("CARD");
        String token = merchantToken(merchant);
        assertThat(updateMethod(token, "QR", true).statusCode()).isEqualTo(200);
        var first = HTTP.sendAsync(writeRequest("PUT", "/api/merchant/payment-methods/CARD", token, Map.of("active", false)),
                HttpResponse.BodyHandlers.ofString());
        var second = HTTP.sendAsync(writeRequest("PUT", "/api/merchant/payment-methods/QR", token, Map.of("active", false)),
                HttpResponse.BodyHandlers.ofString());
        assertThat(List.of(first.get(15, TimeUnit.SECONDS).statusCode(), second.get(15, TimeUnit.SECONDS).statusCode()))
                .containsExactlyInAnyOrder(200, 409);
        assertThat(body(get("/api/merchant/payment-methods", token)).size()).isEqualTo(1);
    }

    @Test
    void integrationSecretIsIssuedOnceHashedAndIsolatedByMerchant() throws Exception {
        var merchant = register("CARD");
        var other = register("QR");
        String token = merchantToken(merchant);
        String otherToken = merchantToken(other);
        String path = "/api/merchant/integration";
        var urls = integrationUrls();
        assertThat(body(get(path, token)).path("status").asText()).isEqualTo("NOT_CONFIGURED");
        assertThat(put(path, token, urls).statusCode()).isEqualTo(404);
        var invalid = post(path, token, Map.of("callbackUrl", "http://parking.example.test",
                "successUrl", urls.get("successUrl"), "failedUrl", urls.get("failedUrl"), "errorUrl", urls.get("errorUrl")));
        assertThat(invalid.statusCode()).isEqualTo(400);
        long auditBefore = auditCount("INTEGRATION_KEY_CHANGE", "SUCCESS");
        var issued = post(path + "?merchantId=" + other.id(), token, urls);
        assertThat(issued.statusCode()).isEqualTo(201);
        assertThat(issued.headers().firstValue("Cache-Control").orElse("")).contains("no-store");
        var payload = body(issued);
        var integration = payload.path("integration");
        assertThat(integration.path("merchantId").asText()).isEqualTo(merchant.id().toString());
        assertThat(integration.path("status").asText()).isEqualTo("ACTIVE");
        String keyId = integration.path("apiKeyId").asText();
        String secret = payload.path("apiSecret").asText();
        assertThat(Base64.getUrlDecoder().decode(secret)).hasSize(32);
        String expected = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(secret.getBytes(StandardCharsets.US_ASCII)));
        var stored = database.queryForObject("SELECT api_key_hash FROM merchant_integrations WHERE merchant_id = ?",
                String.class, merchant.id());
        assertThat(expected.equals(stored)).isTrue();
        assertThat(auditCount("INTEGRATION_KEY_CHANGE", "SUCCESS")).isEqualTo(auditBefore + 1);
        var status = get(path, token);
        assertThat(body(status).path("apiKeyId").asText()).isEqualTo(keyId);
        assertThat(status.body().contains(secret) || status.body().contains(expected)).isFalse();
        assertThat(body(get(path + "?merchantId=" + merchant.id(), otherToken)).path("status").asText())
                .isEqualTo("NOT_CONFIGURED");
        assertThat(put(path, otherToken, urls).statusCode()).isEqualTo(404);
        assertThat(post(path, token, urls).statusCode()).isEqualTo(409);
        var updated = put(path, token, Map.of("callbackUrl", "https://parking.example.test/callback-v2?version=2",
                "successUrl", urls.get("successUrl"), "failedUrl", urls.get("failedUrl"), "errorUrl", urls.get("errorUrl")));
        assertThat(updated.statusCode()).isEqualTo(200);
        assertThat(body(updated).path("apiKeyId").asText()).isEqualTo(keyId);
        assertThat(body(updated).path("urls").path("callbackUrl").asText())
                .isEqualTo("https://parking.example.test/callback-v2?version=2");
        assertThat(body(updated).has("apiSecret")).isFalse();
    }

    @Test
    void temporaryTokenCannotUseDashboardBusinessRoutes() throws Exception {
        var merchant = register("CARD");
        var login = login(merchant.email(), merchant.temporaryPassword());
        String token = body(login).path("accessToken").asText();
        assertThat(get("/api/merchant/profile", token).statusCode()).isEqualTo(403);
        assertThat(get("/api/merchant/payment-methods/catalog", token).statusCode()).isEqualTo(403);
        assertThat(updateMethod(token, "QR", true).statusCode()).isEqualTo(403);
        assertThat(get("/api/merchant/integration", token).statusCode()).isEqualTo(403);
        assertThat(post("/api/merchant/integration", token, integrationUrls()).statusCode()).isEqualTo(403);
    }

    private JsonNode methodState(HttpResponse<String> response, String code) {
        for (var method : body(response)) {
            if (method.path("code").asText().equals(code)) {
                return method;
            }
        }
        throw new AssertionError("Method missing from catalog: " + code);
    }

    private Map<String, String> integrationUrls() {
        return Map.of("callbackUrl", "https://parking.example.test/callback",
                "successUrl", "https://parking.example.test/success",
                "failedUrl", "https://parking.example.test/failed",
                "errorUrl", "https://parking.example.test/interrupted");
    }

    private String merchantToken(RegisteredMerchant merchant) throws Exception {
        var loggedIn = login(merchant.email(), merchant.temporaryPassword());
        assertThat(loggedIn.statusCode()).isEqualTo(200);
        var changed = changePassword(body(loggedIn).path("accessToken").asText(),
                merchant.temporaryPassword(), UUID.randomUUID().toString());
        assertThat(changed.statusCode()).isEqualTo(200);
        return body(changed).path("accessToken").asText();
    }

    private HttpResponse<String> updateMethod(String token, String code, boolean active) throws Exception {
        return put("/api/merchant/payment-methods/" + code, token, Map.of("active", active));
    }

    private HttpResponse<String> put(String path, String token, Map<String, ?> fields) throws Exception {
        return HTTP.send(writeRequest("PUT", path, token, fields), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> preflight(String origin) throws Exception {
        var request = HttpRequest.newBuilder(uri("/api/auth/login"))
                .header("Origin", origin)
                .header("Access-Control-Request-Method", "POST")
                .header("Access-Control-Request-Headers", "Content-Type")
                .method("OPTIONS", HttpRequest.BodyPublishers.noBody()).build();
        return HTTP.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private void assertUnauthorized(HttpResponse<String> response) {
        assertThat(response.statusCode()).isEqualTo(401);
        assertThat(body(response).path("code").asText()).isEqualTo("authentication_required");
    }

    private RegisteredMerchant register(String method) throws Exception {
        var response = post("/api/admin/merchants", adminToken(), Map.of(
                "name", "Test Merchant", "email", freshEmail(), "initialPaymentMethod", method));
        assertThat(response.statusCode()).isEqualTo(201);
        var data = body(response);
        return new RegisteredMerchant(UUID.fromString(data.path("merchantId").asText()),
                data.path("email").asText(), data.path("temporaryPassword").asText());
    }

    private String adminToken() throws Exception {
        var response = login(ADMIN_EMAIL, ADMIN_PASSWORD);
        assertThat(response.statusCode()).isEqualTo(200);
        return body(response).path("accessToken").asText();
    }

    private HttpResponse<String> login(String email, String password) throws Exception {
        return post("/api/auth/login", null, Map.of("email", email, "password", password));
    }

    private HttpResponse<String> changePassword(String token, String current, String replacement) throws Exception {
        return post("/api/auth/change-password", token, Map.of("currentPassword", current, "newPassword", replacement));
    }

    private HttpResponse<String> post(String path, String token, Map<String, String> fields) throws Exception {
        return HTTP.send(postRequest(path, token, fields), HttpResponse.BodyHandlers.ofString());
    }

    private HttpRequest postRequest(String path, String token, Map<String, String> fields) {
        return writeRequest("POST", path, token, fields);
    }

    private HttpRequest writeRequest(String method, String path, String token, Map<String, ?> fields) {
        return request(path, token).header("Content-Type", "application/json")
                .method(method, HttpRequest.BodyPublishers.ofString(json.writeValueAsString(fields))).build();
    }

    private HttpResponse<String> get(String path, String token) throws Exception {
        return HTTP.send(request(path, token).GET().build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpRequest.Builder request(String path, String token) {
        var builder = HttpRequest.newBuilder(uri(path)).timeout(Duration.ofSeconds(10));
        if (token != null) {
            builder.header("Authorization", "Bearer " + token);
        }
        return builder;
    }

    private URI uri(String path) {
        return URI.create("http://127.0.0.1:" + port + path);
    }

    private JsonNode body(HttpResponse<String> response) {
        return json.readTree(response.body());
    }

    private long auditCount(String event, String outcome) {
        return database.queryForObject("SELECT count(*) FROM audit_events WHERE event_type = ? AND outcome = ?",
                Long.class, event, outcome);
    }

    private long merchantCount() {
        return database.queryForObject("SELECT count(*) FROM merchants", Long.class);
    }

    private String freshEmail() {
        return UUID.randomUUID() + "@example.test";
    }

    private record RegisteredMerchant(UUID id, String email, String temporaryPassword) {
    }
}
