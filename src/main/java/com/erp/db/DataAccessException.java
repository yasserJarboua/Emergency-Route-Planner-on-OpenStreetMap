package com.erp.db;

/** A database operation failed. Unchecked, so the DAO interfaces stay simple. */
public class DataAccessException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public DataAccessException(String message, Throwable cause) {
        super(message, cause);
    }
}
