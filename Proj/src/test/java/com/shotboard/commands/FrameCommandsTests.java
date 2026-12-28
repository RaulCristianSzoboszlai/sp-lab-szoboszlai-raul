package com.shotboard.commands;

import com.shotboard.controllers.BadRequestException;
import com.shotboard.models.Shot;
import com.shotboard.storage.FrameImageProxy;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit tests of the commands on the storyboard frame of a shot.
 */
class FrameCommandsTests extends CommandTestSupport {

    private final MultipartFile file = new MockMultipartFile("file", new byte[]{1});

    @Test
    void theFirstUploadStoresTheImageThenTheShot() {
        when(frames.save(SHOT_ID, file)).thenReturn("shot-100.png");

        Shot saved = new UploadFrameCommand(context, SHOT_ID, file).execute();

        assertEquals("shot-100.png", saved.getFrameImage());
        InOrder order = inOrder(frames, shots);
        order.verify(frames).save(SHOT_ID, file);
        order.verify(shots).save(shot);
        verify(frames, never()).delete(any());
    }

    @Test
    void replacingAPngWithAJpgDeletesThePngAfterTheShotIsSaved() {
        shot.setFrameImage("shot-100.png");
        when(frames.save(SHOT_ID, file)).thenReturn("shot-100.jpg");

        assertEquals("shot-100.jpg", new UploadFrameCommand(context, SHOT_ID, file).execute().getFrameImage());

        InOrder order = inOrder(frames, shots);
        order.verify(frames).save(SHOT_ID, file);
        order.verify(shots).save(shot);
        order.verify(frames).delete("shot-100.png");
    }

    @Test
    void replacingAnImageOfTheSameTypeDeletesNothing() {
        // the storage already replaced the file with the same name: deleting it here would lose the new image
        shot.setFrameImage("shot-100.png");
        when(frames.save(SHOT_ID, file)).thenReturn("shot-100.png");

        new UploadFrameCommand(context, SHOT_ID, file).execute();
        verify(frames, never()).delete(any());
    }

    @Test
    void aRejectedImageLeavesTheShotUnchanged() {
        shot.setFrameImage("shot-100.png");
        when(frames.save(SHOT_ID, file)).thenThrow(new BadRequestException("Only PNG or JPG images are accepted"));

        assertBadRequest("Only PNG or JPG images are accepted", new UploadFrameCommand(context, SHOT_ID, file));
        assertEquals("shot-100.png", shot.getFrameImage());
        verify(shots, never()).save(any());
        verify(frames, never()).delete(any());
    }

    @Test
    void uploadForAnUnknownShotStoresNothing() {
        assertNotFound("Shot with id 42 does not exist", new UploadFrameCommand(context, UNKNOWN_ID, file));
        verifyNoInteractions(frames);
    }

    @Test
    void deleteClearsTheShotThenRemovesTheImage() {
        shot.setFrameImage("shot-100.png");

        assertFalse(new DeleteFrameCommand(context, SHOT_ID).execute().hasFrame());

        InOrder order = inOrder(shots, frames);
        order.verify(shots).save(shot);
        order.verify(frames).delete("shot-100.png");
    }

    @Test
    void aShotWithoutAFrameIsNotFound() {
        assertNotFound("Shot with id 100 has no storyboard frame", new DeleteFrameCommand(context, SHOT_ID));
        assertNotFound("Shot with id 100 has no storyboard frame", new GetFrameCommand(context, SHOT_ID));
        verify(shots, never()).save(any());
        verifyNoInteractions(frames);
    }

    @Test
    void getReturnsTheProxyWithoutLoadingTheContent() {
        shot.setFrameImage("shot-100.png");
        FrameImageProxy proxy = mock(FrameImageProxy.class);
        when(proxy.exists()).thenReturn(true);
        when(frames.load("shot-100.png")).thenReturn(proxy);

        assertSame(proxy, new GetFrameCommand(context, SHOT_ID).execute());
        verify(proxy, never()).getContent();
    }

    @Test
    void anImageMissingFromTheStorageIsNotFound() {
        shot.setFrameImage("shot-100.png");
        when(frames.load("shot-100.png")).thenReturn(mock(FrameImageProxy.class)); // exists() = false

        assertNotFound("The storyboard frame of shot 100 is missing from the storage",
                new GetFrameCommand(context, SHOT_ID));
    }
}
