package rs.sep.psp.web;

import jakarta.servlet.http.HttpServletRequest;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import rs.sep.psp.audit.AuditEventType;
import rs.sep.psp.audit.AuditOutcome;
import rs.sep.psp.audit.PortalAuditService;
import rs.sep.psp.identity.PortalPrincipal;

@RestControllerAdvice
class PortalApiExceptionHandler {

    private final PortalAuditService audit;

    PortalApiExceptionHandler(PortalAuditService audit) {
        this.audit = audit;
    }

    @ExceptionHandler(PortalApiException.class)
    ResponseEntity<ApiError> handlePortalFailure(PortalApiException error, HttpServletRequest request) {
        // The authentication service records credential failures itself with the known account.
        if (!"invalid_credentials".equals(error.code())) {
            auditFailure(request);
        }
        return response(error.status(), error.code(), error.getMessage());
    }

    @ExceptionHandler({MethodArgumentNotValidException.class, HttpMessageNotReadableException.class,
            MethodArgumentTypeMismatchException.class, MissingRequestHeaderException.class})
    ResponseEntity<ApiError> invalidInput(HttpServletRequest request) {
        auditFailure(request);
        return response(HttpStatus.BAD_REQUEST, "invalid_request", "Request fields are missing or invalid.");
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<ApiError> integrityViolation(DataIntegrityViolationException error, HttpServletRequest request) {
        auditFailure(request);
        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
            if (cause instanceof ConstraintViolationException violation
                    && "portal_users_email_key".equals(violation.getConstraintName())) {
                return response(HttpStatus.CONFLICT, "email_in_use", "Email is already in use.");
            }
        }
        return response(HttpStatus.INTERNAL_SERVER_ERROR, "request_failed", "The request could not be completed.");
    }

    private void auditFailure(HttpServletRequest request) {
        AuditEventType event = switch (request.getRequestURI()) {
            case "/api/auth/login" -> AuditEventType.LOGIN;
            case "/api/auth/change-password" -> AuditEventType.PASSWORD_CHANGE;
            case "/api/admin/merchants" -> AuditEventType.MERCHANT_REGISTRATION;
            default -> null;
        };
        if (event == null) {
            return;
        }
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        PortalPrincipal principal = authentication != null
                && authentication.getPrincipal() instanceof PortalPrincipal user ? user : null;
        audit.record(event, AuditOutcome.FAILURE,
                principal == null ? null : principal.id(), principal == null ? null : principal.merchantId());
    }

    private ResponseEntity<ApiError> response(HttpStatus status, String code, String message) {
        return ResponseEntity.status(status).body(new ApiError(code, message));
    }
}
