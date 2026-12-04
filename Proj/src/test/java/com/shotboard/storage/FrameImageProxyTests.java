package com.shotboard.storage;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests of the Proxy pattern: the proxy answers metadata without loading the image.
 */
class FrameImageProxyTests {

    @TempDir
    Path folder;

    @Test
    void contentIsLoadedOnlyWhenRequested() throws Exception {
        byte[] bytes = {(byte) 0x89, 'P', 'N', 'G', 1, 2, 3};
        Path file = Files.write(folder.resolve("shot-7.png"), bytes);

        FrameImageProxy proxy = new FrameImageProxy(file);
        assertTrue(proxy.exists());
        assertEquals("shot-7.png", proxy.getFilename());
        assertEquals("image/png", proxy.getContentType());
        assertEquals(bytes.length, proxy.getSize());
        assertEquals(Files.getLastModifiedTime(file).toInstant(), proxy.getLastModified());
        assertFalse(proxy.isLoaded(), "metadata must not load the real image");

        assertArrayEquals(bytes, proxy.getContent());
        assertTrue(proxy.isLoaded());

        // the real image is created once: changing the file afterwards does not reload it
        Files.write(file, new byte[]{9});
        assertArrayEquals(bytes, proxy.getContent());
    }

    @Test
    void missingFileIsReportedWithoutLoading() {
        FrameImageProxy proxy = new FrameImageProxy(folder.resolve("shot-8.jpg"));
        assertFalse(proxy.exists());
        assertEquals("image/jpeg", proxy.getContentType());
        assertFalse(proxy.isLoaded());
    }
}
