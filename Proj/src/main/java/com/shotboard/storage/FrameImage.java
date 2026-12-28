package com.shotboard.storage;

import java.time.Instant;

/**
 * Proxy pattern - Subject participant: a storyboard frame image stored in MongoDB GridFS.
 * Implemented by the {@link RealFrameImage} (bytes loaded in memory) and by the {@link FrameImageProxy}
 * (stands in for the real image and loads it only when its content is really needed).
 */
public interface FrameImage {

    String getFilename();

    String getContentType();

    long getSize();

    Instant getLastModified();

    byte[] getContent();
}
