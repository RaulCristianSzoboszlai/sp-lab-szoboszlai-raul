package com.shotboard.storage;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;

/**
 * Proxy pattern - Proxy participant (virtual proxy): has the same interface as the {@link RealFrameImage},
 * answers the cheap questions (name, type, size, last modification) from the file system metadata,
 * and creates the real image - reading all its bytes - only the first time {@link #getContent()} is called.
 * <p>
 * Thanks to it, the frame endpoint can answer "304 Not Modified" to a browser that already has the image
 * cached, without ever loading the file in memory.
 */
public class FrameImageProxy implements FrameImage {

    private final Path path;
    private RealFrameImage realImage;

    public FrameImageProxy(Path path) {
        this.path = path;
    }

    public boolean exists() {
        return Files.isRegularFile(path);
    }

    /**
     * True once the real image (the bytes) has been loaded.
     */
    public boolean isLoaded() {
        return realImage != null;
    }

    @Override
    public String getFilename() {
        return path.getFileName().toString();
    }

    @Override
    public String getContentType() {
        return FrameStorage.contentTypeOf(getFilename());
    }

    @Override
    public long getSize() {
        if (realImage != null) {
            return realImage.getSize();
        }
        try {
            return Files.size(path);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public Instant getLastModified() {
        if (realImage != null) {
            return realImage.getLastModified();
        }
        try {
            return Files.getLastModifiedTime(path).toInstant();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public byte[] getContent() {
        return loadImage().getContent();
    }

    private RealFrameImage loadImage() {
        if (realImage == null) {
            realImage = new RealFrameImage(path);
        }
        return realImage;
    }
}
