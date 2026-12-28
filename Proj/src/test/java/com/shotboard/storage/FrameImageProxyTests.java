package com.shotboard.storage;

import com.mongodb.client.gridfs.model.GridFSFile;
import org.bson.BsonObjectId;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.gridfs.GridFsOperations;
import org.springframework.data.mongodb.gridfs.GridFsResource;

import java.io.ByteArrayInputStream;
import java.time.Instant;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Unit tests of the Proxy pattern: the proxy answers metadata without downloading the image from GridFS.
 */
@Tag("unit")
class FrameImageProxyTests {

    private static final byte[] BYTES = {(byte) 0x89, 'P', 'N', 'G', 1, 2, 3};
    private static final Instant UPLOADED = Instant.parse("2026-12-28T10:15:30.123Z");

    private final GridFsOperations gridFs = mock(GridFsOperations.class);

    @Test
    void contentIsLoadedOnlyOnceAndOnlyWhenRequested() {
        GridFSFile file = new GridFSFile(new BsonObjectId(), "shot-7.png", BYTES.length, 255 * 1024,
                Date.from(UPLOADED), null);
        when(gridFs.getResource(file)).thenReturn(new GridFsResource(file, new ByteArrayInputStream(BYTES)));

        FrameImageProxy proxy = new FrameImageProxy("shot-7.png", file, gridFs);
        assertTrue(proxy.exists());
        assertEquals("shot-7.png", proxy.getFilename());
        assertEquals("image/png", proxy.getContentType());
        assertEquals(BYTES.length, proxy.getSize());
        assertEquals(UPLOADED, proxy.getLastModified());
        assertFalse(proxy.isLoaded(), "metadata must not load the real image");
        verifyNoInteractions(gridFs);

        assertArrayEquals(BYTES, proxy.getContent());
        assertTrue(proxy.isLoaded());

        // the real image is created once: asking again does not download it again
        assertArrayEquals(BYTES, proxy.getContent());
        verify(gridFs, times(1)).getResource(file);
    }

    @Test
    void missingImageIsReportedWithoutLoading() {
        FrameImageProxy proxy = new FrameImageProxy("shot-8.jpg", null, gridFs);
        assertFalse(proxy.exists());
        assertEquals("image/jpeg", proxy.getContentType());
        assertThrows(IllegalStateException.class, proxy::getContent);
        assertFalse(proxy.isLoaded());
        verifyNoInteractions(gridFs);
    }
}
