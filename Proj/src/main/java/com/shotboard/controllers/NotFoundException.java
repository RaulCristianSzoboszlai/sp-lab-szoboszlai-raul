package com.shotboard.controllers;

/**
 * Thrown when a requested movie / scene / shot does not exist; translated to HTTP 404.
 */
public class NotFoundException extends RuntimeException {

    public NotFoundException(String message) {
        super(message);
    }

    public static NotFoundException of(String entity, Object id) {
        return new NotFoundException(entity + " with id " + id + " does not exist");
    }
}
