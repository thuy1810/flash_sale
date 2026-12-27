package com.efss.shared;

import org.springframework.http.HttpStatus;

public class EfssException extends RuntimeException {
    private final HttpStatus status;
    private final String code;
    private final boolean requireCaptcha;

    public EfssException(HttpStatus status, String code, String message) {
        this(status, code, message, false);
    }

    public EfssException(HttpStatus status, String code, String message, boolean requireCaptcha) {
        super(message);
        this.status = status;
        this.code = code;
        this.requireCaptcha = requireCaptcha;
    }

    public HttpStatus getStatus() { return status; }
    public String getCode() { return code; }
    public boolean isRequireCaptcha() { return requireCaptcha; }

    public static EfssException badRequest(String message) {
        return new EfssException(HttpStatus.BAD_REQUEST, "BAD_REQUEST", message);
    }

    public static EfssException badRequest(String code, String message) {
        return new EfssException(HttpStatus.BAD_REQUEST, code, message);
    }

    public static EfssException unauthorized(String message) {
        return new EfssException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", message);
    }

    public static EfssException forbidden(String message) {
        return new EfssException(HttpStatus.FORBIDDEN, "FORBIDDEN", message);
    }

    public static EfssException notFound(String message) {
        return new EfssException(HttpStatus.NOT_FOUND, "NOT_FOUND", message);
    }

    public static EfssException conflict(String message) {
        return new EfssException(HttpStatus.CONFLICT, "CONFLICT", message);
    }

    public static EfssException tooManyRequests(String message, boolean requireCaptcha) {
        return new EfssException(HttpStatus.TOO_MANY_REQUESTS, "RATE_LIMIT_EXCEEDED", message, requireCaptcha);
    }

    public static EfssException serviceUnavailable(String code, String message) {
        return new EfssException(HttpStatus.SERVICE_UNAVAILABLE, code, message);
    }
}
