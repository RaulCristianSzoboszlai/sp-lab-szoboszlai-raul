package com.shotboard.storage;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;

/**
 * Proxy pattern - RealSubject participant: the frame image with all its bytes read from disk.
 * Creating it is the expensive operation (up to 5 MB read in memory), so it is created only by the
 * {@link FrameImageProxy}, and only when the content is requested.
 */
public class RealFrameImage implements FrameImage {

    private final String filename;
    private final String contentType;
    private final Instant lastModified;
    private final byte[] content;

    public RealFrameImage(Path path) {
        try {
            this.filename = path.getFileName().toString();
            this.contentType = FrameStorage.contentTypeOf(filename);
            this.lastModified = Files.getLastModifiedTime(path).toInstant();
            this.content = Files.readAllBytes(path);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read the storyboard frame " + path.getFileName(), e);
        }
    }

    @Override
    public String getFilename() {
        return filename;
    }

    @Override
    public String getContentType() {
        return contentType;
    }

    @Override
    public long getSize() {
        return content.length;
    }

    @Override
    public Instant getLastModified() {
        return lastModified;
    }

    @Override
    public byte[] getContent() {
        return content;
    }
}
