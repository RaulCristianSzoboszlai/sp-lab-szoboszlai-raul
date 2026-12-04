package com.shotboard.commands;

import com.shotboard.controllers.NotFoundException;
import com.shotboard.models.Movie;
import com.shotboard.persistence.CrudRepository;

/**
 * Command pattern - Receiver side: shared context of the commands; stores the repositories
 * used to access the data layer, plus small helpers used by several commands.
 */
public class CommandContext {

    private final CrudRepository<Movie, Long> moviesRepository;

    public CommandContext(CrudRepository<Movie, Long> moviesRepository) {
        this.moviesRepository = moviesRepository;
    }

    public CrudRepository<Movie, Long> getMoviesRepository() {
        return moviesRepository;
    }

    Movie requireMovie(Long id) {
        return moviesRepository.findById(id).orElseThrow(() -> NotFoundException.of("Movie", id));
    }

    /**
     * Trims the value; blank values become null.
     */
    static String clean(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    static String requireText(String value, String field) {
        String cleaned = clean(value);
        if (cleaned == null) {
            throw new IllegalArgumentException(field + " is required");
        }
        return cleaned;
    }

    static String maxLength(String value, int max, String field) {
        if (value != null && value.length() > max) {
            throw new IllegalArgumentException(field + " must have at most " + max + " characters");
        }
        return value;
    }
}
