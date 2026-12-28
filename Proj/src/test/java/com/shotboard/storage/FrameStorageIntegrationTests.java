package com.shotboard.storage;

import com.shotboard.ShotBoardIntegrationTest;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.mock.web.MockMultipartFile;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * What really ends up in the GridFS collections ({@code fs.files}, {@code fs.chunks}) of MongoDB.
 */
@ShotBoardIntegrationTest
class FrameStorageIntegrationTests {

    private static final byte[] PNG_SIGNATURE = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};

    @Autowired
    private FrameStorage storage;

    @Autowired
    private MongoTemplate mongo;

    /**
     * A file with a PNG signature, filled with the given value.
     */
    private static byte[] png(int size, int fill) {
        byte[] content = new byte[size];
        Arrays.fill(content, (byte) fill);
        System.arraycopy(PNG_SIGNATURE, 0, content, 0, PNG_SIGNATURE.length);
        return content;
    }

    private static MockMultipartFile upload(byte[] content) {
        return new MockMultipartFile("file", "../evil.png", "image/png", content);
    }

    private List<Document> files(String filename) {
        return mongo.getCollection("fs.files").find(new Document("filename", filename)).into(new ArrayList<>());
    }

    private long chunksOf(Document file) {
        return mongo.getCollection("fs.chunks").countDocuments(new Document("files_id", file.get("_id")));
    }

    @Test
    void anImageIsStoredAsMetadataAndChunks() {
        byte[] content = png(600 * 1024, 1); // more than two chunks of 255 KB

        assertEquals("shot-900001.png", storage.save(900001, upload(content)));

        List<Document> files = files("shot-900001.png");
        assertEquals(1, files.size());
        assertEquals(content.length, ((Number) files.getFirst().get("length")).longValue());
        assertEquals("image/png", files.getFirst().get("metadata", Document.class).getString("_contentType"));
        assertEquals(3, chunksOf(files.getFirst()));

        FrameImageProxy frame = storage.load("shot-900001.png");
        assertEquals(content.length, frame.getSize());
        assertFalse(frame.isLoaded());
        assertArrayEquals(content, frame.getContent());
    }

    @Test
    void replacingAnImageLeavesNoOldFileOrChunksBehind() {
        storage.save(900002, upload(png(600 * 1024, 1)));
        Document old = files("shot-900002.png").getFirst();
        byte[] replacement = png(1000, 2);

        storage.save(900002, upload(replacement));

        assertEquals(1, files("shot-900002.png").size());
        assertEquals(0, chunksOf(old));
        assertArrayEquals(replacement, storage.load("shot-900002.png").getContent());
    }

    @Test
    void deleteRemovesTheFileAndItsChunksAndIgnoresUnknownNames() {
        storage.save(900003, upload(png(1000, 1)));
        Document stored = files("shot-900003.png").getFirst();
        assertTrue(storage.exists("shot-900003.png"));

        storage.delete("shot-900003.png");

        assertFalse(storage.exists("shot-900003.png"));
        assertEquals(0, chunksOf(stored));
        assertFalse(storage.load("shot-900003.png").exists());

        assertDoesNotThrow(() -> storage.delete("shot-900003.png")); // already deleted
        assertDoesNotThrow(() -> storage.delete(null));
        assertDoesNotThrow(() -> storage.delete("../evil.png"));
        assertFalse(storage.exists("../evil.png"));
        assertThrows(IllegalStateException.class, () -> storage.load("../evil.png"));
    }
}
