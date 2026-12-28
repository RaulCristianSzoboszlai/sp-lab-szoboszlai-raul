package com.shotboard.storage;

import com.mongodb.MongoException;
import com.mongodb.client.MongoIterable;
import com.mongodb.client.gridfs.GridFSFindIterable;
import com.mongodb.client.gridfs.model.GridFSFile;
import com.shotboard.TestImages;
import com.shotboard.controllers.BadRequestException;
import org.bson.BsonObjectId;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.gridfs.GridFsOperations;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collection;
import java.util.Date;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/**
 * Unit tests of the storage of the frames, with a mock GridFS: which files are accepted and what is sent to GridFS.
 */
@Tag("unit")
class FrameStorageTests {

    private final GridFsOperations gridFs = mock(GridFsOperations.class);
    private final FrameStorage storage = new FrameStorage(gridFs);

    /**
     * GridFS already contains these images with the name of the uploaded one.
     */
    @SuppressWarnings("unchecked")
    private void alreadyStored(ObjectId... ids) {
        GridFSFindIterable files = mock(GridFSFindIterable.class);
        MongoIterable<Object> mapped = mock(MongoIterable.class);
        when(gridFs.find(any(Query.class))).thenReturn(files);
        when(files.map(any())).thenReturn(mapped);
        when(mapped.into(any())).thenAnswer(call -> {
            Collection<Object> target = call.getArgument(0);
            target.addAll(Arrays.asList(ids));
            return target;
        });
    }

    private static MultipartFile upload(String type, byte[] content) {
        return new MockMultipartFile("file", "../../my photo.exe", type, content);
    }

    private void assertStored(String filename, String contentType, byte[] content) throws IOException {
        ArgumentCaptor<InputStream> stream = ArgumentCaptor.forClass(InputStream.class);
        verify(gridFs).store(stream.capture(), eq(filename), eq(contentType));
        assertArrayEquals(content, stream.getValue().readAllBytes());
    }

    private void assertRejected(String message, MultipartFile file) {
        assertEquals(message, assertThrows(BadRequestException.class, () -> storage.save(7, file)).getMessage());
        verifyNoInteractions(gridFs);
    }

    @Test
    void aPngIsStoredWholeUnderAGeneratedName() throws IOException {
        alreadyStored();
        assertEquals("shot-7.png", storage.save(7, upload("image/png", TestImages.png())));
        assertStored("shot-7.png", "image/png", TestImages.png());
        verify(gridFs, never()).delete(any());
    }

    @Test
    void aJpgIsStoredAsJpeg() throws IOException {
        alreadyStored();
        assertEquals("shot-7.jpg", storage.save(7, upload("IMAGE/JPEG", TestImages.jpg())));
        assertStored("shot-7.jpg", "image/jpeg", TestImages.jpg());
    }

    @Test
    void theContentDecidesTheTypeNotTheDeclaredOne() throws IOException {
        alreadyStored();
        assertEquals("shot-7.jpg", storage.save(7, upload("image/png", TestImages.jpg())));
        assertEquals("shot-8.png", storage.save(8, upload(null, TestImages.png())));
    }

    @Test
    void emptyFilesAreRejected() {
        assertRejected("The storyboard frame file is empty", null);
        assertRejected("The storyboard frame file is empty", upload("image/png", new byte[0]));
    }

    @Test
    void otherTypesAreRejected() throws IOException {
        String message = "Only PNG or JPG images are accepted";
        byte[] gif = "GIF89a..........".getBytes(StandardCharsets.US_ASCII);
        assertRejected(message, upload("image/gif", gif));
        assertRejected(message, upload("image/png", gif)); // declared as PNG, but it is not one
        assertRejected(message, upload("image/jpeg", "just some text".getBytes(StandardCharsets.US_ASCII)));
        assertRejected(message, upload("text/plain", TestImages.png()));
        assertRejected(message, upload("image/png", Arrays.copyOf(TestImages.png(), 7))); // incomplete signature
        assertRejected(message, upload("image/jpeg", new byte[]{(byte) 0xFF, (byte) 0xD8}));
    }

    @Test
    void theOldImageIsDeletedOnlyAfterTheNewOneIsStored() throws IOException {
        ObjectId old = new ObjectId();
        alreadyStored(old);

        storage.save(7, upload("image/png", TestImages.png()));

        ArgumentCaptor<Query> deleted = ArgumentCaptor.forClass(Query.class);
        InOrder order = inOrder(gridFs);
        order.verify(gridFs).store(any(InputStream.class), eq("shot-7.png"), eq("image/png"));
        order.verify(gridFs).delete(deleted.capture());
        // by id, not by name: the name would match the new image too
        assertEquals(new Document("_id", new Document("$in", List.of(old))), deleted.getValue().getQueryObject());
    }

    @Test
    void aFailedUploadKeepsTheOldImage() throws IOException {
        alreadyStored(new ObjectId());
        when(gridFs.store(any(InputStream.class), anyString(), anyString())).thenThrow(new MongoException("network"));

        MultipartFile file = upload("image/png", TestImages.png());
        assertThrows(MongoException.class, () -> storage.save(7, file));
        verify(gridFs, never()).delete(any());
    }

    @Test
    void anUnreadableUploadIsAnError() throws IOException {
        MultipartFile file = mock(MultipartFile.class);
        when(file.getContentType()).thenReturn("image/png");
        when(file.getInputStream()).thenThrow(new IOException("connection reset"));

        assertThrows(UncheckedIOException.class, () -> storage.save(7, file));
        verifyNoInteractions(gridFs);
    }

    @Test
    void deleteRemovesTheImageByName() {
        storage.delete("shot-7.png");

        ArgumentCaptor<Query> query = ArgumentCaptor.forClass(Query.class);
        verify(gridFs).delete(query.capture());
        assertEquals(new Document("filename", "shot-7.png"), query.getValue().getQueryObject());
    }

    @Test
    void aFailedDeleteIsOnlyLogged() {
        doThrow(new MongoException("network")).when(gridFs).delete(any());
        assertDoesNotThrow(() -> storage.delete("shot-7.png"));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "photo.png", "shot-7.gif", "shot-.png", "../shot-7.png", "shot-7.png.exe"})
    void namesThatWereNotGeneratedHereNeverReachGridFs(String filename) {
        storage.delete(filename);
        assertFalse(storage.exists(filename));
        assertThrows(IllegalStateException.class, () -> storage.load(filename));
        verifyNoInteractions(gridFs);
    }

    @Test
    void loadAndExistsReadOnlyTheMetadata() {
        assertFalse(storage.exists("shot-7.png"));
        assertFalse(storage.load("shot-7.png").exists());

        GridFSFile file = new GridFSFile(new BsonObjectId(), "shot-7.png", 5, 255 * 1024, new Date(), null);
        when(gridFs.findOne(any(Query.class))).thenReturn(file);
        assertTrue(storage.exists("shot-7.png"));
        FrameImageProxy proxy = storage.load("shot-7.png");
        assertTrue(proxy.exists());
        assertEquals(5, proxy.getSize());
        assertFalse(proxy.isLoaded());
        verify(gridFs, never()).getResource(any(GridFSFile.class));
    }
}
