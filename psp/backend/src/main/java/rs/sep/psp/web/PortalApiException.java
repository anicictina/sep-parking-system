package rs.sep.psp.web;

import org.springframework.http.HttpStatus;

public class PortalApiException extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    public PortalApiException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    HttpStatus status() {
        return status;
    }

    String code() {
        return code;
    }
}
