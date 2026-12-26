package dev.kestrel.protocol;

/** Thrown when a client sends a request we can't understand. */
public class ProtocolException extends RuntimeException {

    public ProtocolException(String message) {
        super(message);
    }
}
