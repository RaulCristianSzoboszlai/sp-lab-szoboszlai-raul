package com.shotboard.controllers;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Unit tests of the translation exception -> HTTP status and {"error": "..."}.
 */
@Tag("unit")
class ApiExceptionHandlerTests {

    private final ApiExceptionHandler handler = new ApiExceptionHandler();

    private static void assertError(int status, String message, ResponseEntity<Map<String, String>> response) {
        assertEquals(status, response.getStatusCode().value());
        assertEquals(Map.of("error", message), response.getBody());
    }

    @Test
    void theExceptionsOfTheCommandsKeepTheirMessage() {
        assertError(404, "Movie with id 42 does not exist", handler.handleNotFound(NotFoundException.of("Movie", 42)));
        assertError(400, "Title is required", handler.handleBadRequest(new BadRequestException("Title is required")));
    }

    @Test
    void aDuplicateNumberIsAConflictAndDoesNotExposeTheDatabaseMessage() {
        assertError(409, "This number was just taken by another change; reload and try again",
                handler.handleDuplicateKey(new DuplicateKeyException("E11000 duplicate key error collection: shotboard.scenes")));
    }

    @Test
    void uploadProblemsAreExplained() {
        assertError(413, "The storyboard frame must be at most 5 MB",
                handler.handleTooLarge(new MaxUploadSizeExceededException(5 * 1024 * 1024)));
        String message = "Send the image as multipart/form-data in a field named 'file'";
        assertError(400, message, handler.handleBadUpload(new MissingServletRequestPartException("file")));
        assertError(400, message, handler.handleBadUpload(new MultipartException("not multipart")));
    }

    @Test
    void anExceptionWithoutAMessageGetsTheNameOfTheStatus() {
        assertError(400, "Bad Request", handler.handleBadRequest(new BadRequestException(null)));
    }
}
