package com.shotboard.commands;

import com.shotboard.controllers.BadRequestException;
import com.shotboard.models.Movie;
import com.shotboard.models.Scene;

import java.util.Objects;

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
        var scenes = context.getScenesRepository().findAllByParentId(movie.getId());
        if (requested == null) {
            return scenes.stream().mapToInt(Scene::getNumber).max().orElse(0) + 1;
        }
        int number = CommandContext.requirePositive(requested, "Scene number");
        boolean taken = scenes.stream()
                .anyMatch(scene -> scene.getNumber() == number && (self == null || !Objects.equals(scene.getId(), self.getId())));
        if (taken) {
            throw new BadRequestException("Scene number " + number + " already exists in this movie");
        }
        return number;
    }
}
