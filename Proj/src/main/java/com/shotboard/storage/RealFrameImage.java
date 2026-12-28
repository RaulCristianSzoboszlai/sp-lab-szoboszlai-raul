package com.shotboard.storage;

import org.springframework.data.mongodb.gridfs.GridFsResource;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.time.Instant;

/**
 * Proxy pattern - RealSubject participant: the frame image with all its bytes read from MongoDB GridFS.
 * Creating it is the expensive operation (up to 5 MB downloaded from the database server), so it is created
 * only by the {@link FrameImageProxy}, and only when the content is requested.
 */
public class RealFrameImage implements FrameImage {

    private final String filename;
    private final String contentType;
    private final Instant lastModified;
    private final byte[] content;

    public RealFrameImage(GridFsResource resource) {
        this.filename = resource.getFilename();
        this.contentType = FrameStorage.contentTypeOf(filename);
        try (InputStream in = resource.getInputStream()) {
            this.lastModified = Instant.ofEpochMilli(resource.lastModified());
            this.content = in.readAllBytes();
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read the storyboard frame " + filename, e);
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
