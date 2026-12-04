package com.shotboard.commands;

import com.shotboard.controllers.BadRequestException;
import com.shotboard.models.Scene;
import com.shotboard.models.Shot;

/**
 * Validates the editable fields of a shot received from the client and copies them on a {@link Shot}
 * (shared by the create and update commands). The frame image is never copied: it is set only by the upload.
 */
final class ShotFields {

    // one day; protects the runtime sums from absurd values
    static final int MAX_DURATION_SECONDS = 24 * 60 * 60;

    private ShotFields() {
    }

    static void copy(Shot source, Shot target) {
        target.setDescription(CommandContext.maxLength(
                CommandContext.requireText(source.getDescription(), "Description"), 2000, "Description"));
        target.setDialogue(CommandContext.maxLength(CommandContext.clean(source.getDialogue()), 4000, "Dialogue"));
        target.setCameraAngle(source.getCameraAngle());
        int duration = CommandContext.requirePositive(source.getDurationSeconds(), "Duration (seconds)");
        if (duration > MAX_DURATION_SECONDS) {
            throw new BadRequestException("Duration (seconds) must be at most " + MAX_DURATION_SECONDS);
        }
        target.setDurationSeconds(duration);
        target.setLocation(CommandContext.maxLength(CommandContext.clean(source.getLocation()), 255, "Location"));
    }

    /**
     * The number requested by the client, or the next free number of the scene (last + 1) when none was given.
     * A number already used by another shot of the same scene is rejected.
     */
    static int resolveNumber(CommandContext context, Scene scene, Integer requested, Shot self) {
        return CommandContext.resolveNumber(context.getShotsRepository().findAllByParentId(scene.getId()),
                Shot::getNumber, Shot::getId, requested, self == null ? null : self.getId(), "Shot", "scene");
    }
}
