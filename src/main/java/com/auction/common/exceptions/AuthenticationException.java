package com.auction.common.exceptions;

public class AuthenticationException extends RuntimeException {
    // Unchecked
    public AuthenticationException(String message) {
        super(message);
    }
}
