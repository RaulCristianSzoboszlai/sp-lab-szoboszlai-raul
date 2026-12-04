package com.shotboard.commands;

import com.shotboard.models.Movie;

/**
 * Validates the editable fields received from the client and copies them on a {@link Movie}
 * (shared by the create and update commands).
 */
final class MovieFields {

    private MovieFields() {
    }

    static void copy(Movie source, Movie target) {
        target.setTitle(CommandContext.maxLength(CommandContext.requireText(source.getTitle(), "Title"), 255, "Title"));
        target.setGenre(CommandContext.maxLength(CommandContext.clean(source.getGenre()), 255, "Genre"));
        target.setDirector(CommandContext.maxLength(CommandContext.clean(source.getDirector()), 255, "Director"));
        target.setDescription(CommandContext.maxLength(CommandContext.clean(source.getDescription()), 2000, "Description"));
    }
}
