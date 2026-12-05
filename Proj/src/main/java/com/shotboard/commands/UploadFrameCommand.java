package com.shotboard.commands;

import com.shotboard.models.Shot;
import org.springframework.web.multipart.MultipartFile;

/**
 * Command pattern - ConcreteCommand participant: saves (or replaces) the storyboard frame image of a shot.
 */
public class UploadFrameCommand implements Command<Shot> {

    private final CommandContext context;
    private final Long shotId;
    private final MultipartFile file;

    public UploadFrameCommand(CommandContext context, Long shotId, MultipartFile file) {
        this.context = context;
        this.shotId = shotId;
        this.file = file;
    }

    @Override
    public Shot execute() {
        Shot shot = context.requireShot(shotId);
        String previous = shot.getFrameImage();
        String filename = context.getFrameStorage().save(shot.getId(), file);
        shot.setFrameImage(filename);
        Shot saved = context.getShotsRepository().save(shot);
        // e.g. a PNG replaced by a JPG: shot-12.png must not stay behind
        if (previous != null && !previous.equals(filename)) {
            context.getFrameStorage().delete(previous);
        }
        return saved;
    }
}
