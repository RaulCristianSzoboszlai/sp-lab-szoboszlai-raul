package com.shotboard.controllers;

import com.shotboard.commands.*;
import com.shotboard.models.Shot;
import com.shotboard.storage.FrameImage;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.multipart.MultipartFile;

import java.net.URI;
import java.util.List;

/**
 * REST API for the shots of a scene and their storyboard frames. Every operation is delegated to a {@link Command}.
 */
@RestController
@RequestMapping("/api")
public class ShotsController {

    private final CommandContext commandContext;

    public ShotsController(CommandContext commandContext) {
        this.commandContext = commandContext;
    }

    @GetMapping("/scenes/{sceneId}/shots")
    public ResponseEntity<List<Shot>> getShotsOfScene(@PathVariable Long sceneId) {
        return ResponseEntity.ok(new GetShotsOfSceneCommand(commandContext, sceneId).execute());
    }

    @PostMapping("/scenes/{sceneId}/shots")
    public ResponseEntity<Shot> createShot(@PathVariable Long sceneId, @RequestBody Shot shot) {
        Shot saved = new CreateShotCommand(commandContext, sceneId, shot).execute();
        return ResponseEntity.created(URI.create("/api/shots/" + saved.getId())).body(saved);
    }

    @GetMapping("/shots/{id}")
    public ResponseEntity<Shot> getShotById(@PathVariable Long id) {
        return ResponseEntity.ok(new GetShotByIdCommand(commandContext, id).execute());
    }

    @PutMapping("/shots/{id}")
    public ResponseEntity<Shot> updateShot(@PathVariable Long id, @RequestBody Shot shot) {
        return ResponseEntity.ok(new UpdateShotCommand(commandContext, id, shot).execute());
    }

    @DeleteMapping("/shots/{id}")
    public ResponseEntity<Void> deleteShot(@PathVariable Long id) {
        new DeleteShotCommand(commandContext, id).execute();
        return ResponseEntity.noContent().build();
    }

    /**
     * Uploads (or replaces) the storyboard frame: multipart/form-data with the image in the "file" field.
     */
    @PostMapping(value = "/shots/{id}/frame", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Shot> uploadFrame(@PathVariable Long id, @RequestParam("file") MultipartFile file) {
        return ResponseEntity.ok(new UploadFrameCommand(commandContext, id, file).execute());
    }

    /**
     * Serves the storyboard frame ({@code <img src="/api/shots/12/frame">}).
     * If the browser's cached copy is still current (If-Modified-Since), answers 304 and the
     * {@link com.shotboard.storage.FrameImageProxy} never loads the bytes from disk.
     */
    @GetMapping("/shots/{id}/frame")
    public ResponseEntity<byte[]> getFrame(@PathVariable Long id, WebRequest request) {
        FrameImage frame = new GetFrameCommand(commandContext, id).execute();
        long lastModified = frame.getLastModified().toEpochMilli();
        if (request.checkNotModified(lastModified)) {
            return null; // 304 Not Modified, already prepared by checkNotModified
        }
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(frame.getContentType()))
                .lastModified(lastModified)
                .cacheControl(CacheControl.noCache()) // the browser may cache it, but must revalidate
                .body(frame.getContent());
    }

    @DeleteMapping("/shots/{id}/frame")
    public ResponseEntity<Void> deleteFrame(@PathVariable Long id) {
        new DeleteFrameCommand(commandContext, id).execute();
        return ResponseEntity.noContent().build();
    }
}
