package com.beykent.servisrandevu.exception;

/**
 * Cok fazla hatali giris denemesinde firlatilir. HTTP 429 (Too Many Requests) ile eslestirilir.
 */
public class TooManyRequestsException extends RuntimeException {

    private final long retryAfterSeconds;

    public TooManyRequestsException(String message, long retryAfterSeconds) {
        super(message);
        this.retryAfterSeconds = retryAfterSeconds;
    }

    public long getRetryAfterSeconds() {
        return retryAfterSeconds;
    }
}
