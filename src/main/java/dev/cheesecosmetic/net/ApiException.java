package dev.cheesecosmetic.net;

public final class ApiException extends Exception {
    public enum Kind {AUTH, FORBIDDEN, NETWORK, HTTP, FORMAT, TOO_LARGE, BLOCKED_HOST}

    public final Kind kind;
    public final int status;

    public ApiException(Kind kind, String message) {
        super(message);
        this.kind = kind;
        this.status = 0;
    }

    public ApiException(Kind kind, int status, String message) {
        super(message);
        this.kind = kind;
        this.status = status;
    }

    public ApiException(Kind kind, String message, Throwable cause) {
        super(message, cause);
        this.kind = kind;
        this.status = 0;
    }

    public boolean isAuth() {
        return status == 401 || kind == Kind.AUTH;
    }

    public boolean isForbidden() {
        return status == 403 || kind == Kind.FORBIDDEN;
    }
}
