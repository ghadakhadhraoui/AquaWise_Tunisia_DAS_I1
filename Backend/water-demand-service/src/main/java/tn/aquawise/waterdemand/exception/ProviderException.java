package tn.aquawise.waterdemand.exception;

import java.util.List;

/** MS1, MS2 or MS3 refused the call, did not answer, or answered with data that MS4 cannot use. */
public class ProviderException extends RuntimeException {
    public enum Kind { UNAUTHORIZED, FORBIDDEN, NOT_FOUND, INVALID_DATA, UNAVAILABLE }

    private final Kind kind;
    private final List<String> missing;

    public ProviderException(Kind kind) {
        this(kind, List.of());
    }

    public ProviderException(Kind kind, List<String> missing) {
        super(kind.name());
        this.kind = kind;
        this.missing = List.copyOf(missing);
    }

    public Kind kind() { return kind; }
    public List<String> missing() { return missing; }
}
