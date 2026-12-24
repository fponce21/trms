package com.francisco.trms.exceptions;

/** Something the client asked for doesn't exist. The error handler turns it into a 404. */
public class NotFoundException extends RuntimeException {
    public NotFoundException(String message) {
        super(message);
    }
}
