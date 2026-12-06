package ru.ncfu.campus.core;

public class EcampusException extends Exception {
    private static final long serialVersionUID = 1L;
    public enum Kind { AUTHENTICATION, SESSION_EXPIRED, HTTP, NETWORK, TIMEOUT, PARSE, STATE }

    private final Kind kind;

    public EcampusException(Kind kind, String message) {
        super(message);
        this.kind = kind;
    }

    public EcampusException(Kind kind, String message, Throwable cause) {
        super(message, cause);
        this.kind = kind;
    }

    public Kind kind() { return kind; }
}
