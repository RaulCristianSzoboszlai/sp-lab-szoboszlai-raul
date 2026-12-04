package com.shotboard.commands;

import com.shotboard.models.Movie;
import com.shotboard.models.Scene;

/**
 * Validates the editable fields of a scene received from the client and copies them on a {@link Scene}
 * (shared by the create and update commands).
 */
final class SceneFields {

    private SceneFields() {
    }

    static void copy(Scene source, Scene target) {
        target.setTitle(CommandContext.maxLength(CommandContext.requireText(source.getTitle(), "Title"), 255, "Title"));
        target.setDescription(CommandContext.maxLength(CommandContext.clean(source.getDescription()), 2000, "Description"));
        target.setTimeOfDay(source.getTimeOfDay());
    }

    /**
     * The number requested by the client, or the next free number of the movie (last + 1) when none was given.
     * A number already used by another scene of the same movie is rejected.
     */
    static int resolveNumber(CommandContext context, Movie movie, Integer requested, Scene self) {
        return CommandContext.resolveNumber(context.getScenesRepository().findAllByParentId(movie.getId()),
                Scene::getNumber, Scene::getId, requested, self == null ? null : self.getId(), "Scene", "movie");
    }
}
