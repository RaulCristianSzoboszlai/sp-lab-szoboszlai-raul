package com.shotboard.controllers;

/**
 * Thrown when the data sent by the client is invalid (missing title, duplicate number, ...); translated to HTTP 400.
 * A dedicated type, so that unrelated IllegalArgumentExceptions thrown by the frameworks are not exposed as 400.
 */
public class BadRequestException extends RuntimeException {

    public BadRequestException(String message) {
        super(message);
    }
}
