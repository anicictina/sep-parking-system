package rs.sep.psp.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import rs.sep.psp.audit.AuditEventType;
import rs.sep.psp.audit.AuditOutcome;
import rs.sep.psp.audit.PortalAuditService;
import rs.sep.psp.identity.PortalPrincipal;
import rs.sep.psp.web.ApiError;
import tools.jackson.databind.ObjectMapper;

@Component
class SecurityErrorHandler {

    private final ObjectMapper json;
    private final PortalAuditService audit;

    SecurityErrorHandler(ObjectMapper json, PortalAuditService audit) {
        this.json = json;
        this.audit = audit;
    }

    void unauthenticated(HttpServletRequest request, HttpServletResponse response, AuthenticationException exception)
            throws IOException {
        recordDenied(request);
        response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        write(response, HttpServletResponse.SC_UNAUTHORIZED,
                new ApiError("authentication_required", "A valid bearer token is required."));
    }

    void denied(HttpServletRequest request, HttpServletResponse response, AccessDeniedException exception)
            throws IOException {
        var principal = recordDenied(request);
        var error = principal != null && principal.mustChangePassword()
                ? new ApiError("password_change_required", "Change the temporary password first.")
                : new ApiError("access_denied", "Access is denied.");
        write(response, HttpServletResponse.SC_FORBIDDEN, error);
    }

    private PortalPrincipal recordDenied(HttpServletRequest request) {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        PortalPrincipal principal = authentication != null
                && authentication.getPrincipal() instanceof PortalPrincipal user ? user : null;
        if (request.getRequestURI().startsWith(request.getContextPath() + "/api/")) {
            audit.record(AuditEventType.ACCESS_DENIED, AuditOutcome.DENIED,
                    principal == null ? null : principal.id(), principal == null ? null : principal.merchantId());
        }
        return principal;
    }

    private void write(HttpServletResponse response, int status, ApiError error) throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        json.writeValue(response.getOutputStream(), error);
    }
}
