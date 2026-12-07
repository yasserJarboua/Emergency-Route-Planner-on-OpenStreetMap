package com.erp.core;

import java.io.IOException;

/** A web API call failed. The message is written for the user, for example in the offline banner. */
public class ApiException extends IOException {

    private final int statusCode;

    /** @param statusCode the HTTP status, or 0 when there was no answer at all */
    public ApiException(String message, int statusCode) {
        super(message);
        this.statusCode = statusCode;
    }

    public ApiException(String message, Throwable cause) {
        super(message, cause);
        this.statusCode = 0;
    }

    public int statusCode() {
        return statusCode;
    }
}
