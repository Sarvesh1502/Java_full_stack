package com.campusplacement.portal.exception;

/** A request that is well-formed but violates a business rule (mapped to HTTP 400). */
public class BadRequestException extends RuntimeException {

    public BadRequestException(String message) {
        super(message);
    }

}
