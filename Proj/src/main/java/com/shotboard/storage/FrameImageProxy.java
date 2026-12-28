package com.shotboard.storage;

import com.mongodb.client.gridfs.model.GridFSFile;
import org.springframework.data.mongodb.gridfs.GridFsOperations;

import java.time.Instant;

/**
 * Proxy pattern - Proxy participant (virtual proxy): has the same interface as the {@link RealFrameImage},
 * answers the cheap questions (name, type, size, last modification) from the metadata document of the image
 * ({@code fs.files}), and creates the real image - downloading all its bytes from {@code fs.chunks} - only the
 * first time {@link #getContent()} is called.
 * <p>
 * Thanks to it, the frame endpoint can answer "304 Not Modified" to a browser that already has the image
 * cached, without ever downloading the image from the remote database.
 */
public class FrameImageProxy implements FrameImage {

    private final String filename;
    private final GridFSFile file;
    private final GridFsOperations gridFs;
    private RealFrameImage realImage;

    /**
     * @param file metadata of the stored image; null when there is no image with this name
     */
    FrameImageProxy(String filename, GridFSFile file, GridFsOperations gridFs) {
        this.filename = filename;
        this.file = file;
        this.gridFs = gridFs;
    }

    public boolean exists() {
        return file != null;
    }

    /**
     * True once the real image (the bytes) has been loaded.
     */
    public boolean isLoaded() {
        return realImage != null;
    }

    @Override
    public String getFilename() {
        return filename;
    }

    @Override
    public String getContentType() {
        return FrameStorage.contentTypeOf(filename);
    }

    @Override
    public long getSize() {
        return metadata().getLength();
    }

    @Override
    public Instant getLastModified() {
        return metadata().getUploadDate().toInstant();
    }

    @Override
    public byte[] getContent() {
        if (realImage == null) {
            // getResource already contacts the database, so it is not called before the content is needed
            realImage = new RealFrameImage(gridFs.getResource(metadata()));
        }
        return realImage.getContent();
    }

    private GridFSFile metadata() {
        if (file == null) {
            throw new IllegalStateException("The storyboard frame " + filename + " does not exist");
        }
        return file;
    }
}
