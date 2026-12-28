package com.shotboard.commands;

import com.shotboard.models.CameraAngle;
import com.shotboard.models.Shot;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InOrder;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit tests of the commands on shots.
 */
class ShotCommandsTests extends CommandTestSupport {

    private static Shot data(Integer number, Integer seconds) {
        return new Shot(number, " Train leaving ", CameraAngle.WIDE, seconds, " Gara de Nord ");
    }

    @Test
    void createAddsTheShotToTheSceneWithTheNextNumber() {
        Shot data = data(null, 6);
        data.setDialogue(" I'm too late... ");
        data.setFrameImage("shot-1.png"); // set only by the upload

        Shot created = new CreateShotCommand(context, SCENE_ID, data).execute();

        verify(shots).save(created);
        assertEquals("1.3", created.getCode());
        assertEquals("Train leaving", created.getDescription());
        assertEquals("I'm too late...", created.getDialogue());
        assertEquals(CameraAngle.WIDE, created.getCameraAngle());
        assertEquals(6, created.getDurationSeconds());
        assertEquals("Gara de Nord", created.getLocation());
        assertFalse(created.hasFrame());
        assertEquals(List.of(shot, secondShot, created), scene.getShots());
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 86400})
    void aDurationUpToOneDayIsAccepted(int seconds) {
        assertEquals(seconds, new CreateShotCommand(context, SCENE_ID, data(null, seconds)).execute().getDurationSeconds());
    }

    @Test
    void createRejectsInvalidRequestsWithoutSaving() {
        assertNotFound("Scene with id 42 does not exist", new CreateShotCommand(context, UNKNOWN_ID, data(null, 5)));
        assertBadRequest("Shot data is required", new CreateShotCommand(context, SCENE_ID, null));
        assertBadRequest("Description is required",
                new CreateShotCommand(context, SCENE_ID, new Shot(null, " ", null, 5, null)));
        for (Integer seconds : new Integer[]{null, 0, -1}) {
            assertBadRequest("Duration (seconds) must be a positive number",
                    new CreateShotCommand(context, SCENE_ID, data(null, seconds)));
        }
        assertBadRequest("Duration (seconds) must be at most 86400",
                new CreateShotCommand(context, SCENE_ID, data(null, 86401)));
        assertBadRequest("Shot number 2 already exists in this scene",
                new CreateShotCommand(context, SCENE_ID, data(2, 5)));
        Shot longDialogue = data(null, 5);
        longDialogue.setDialogue("x".repeat(4001));
        assertBadRequest("Dialogue must have at most 4000 characters",
                new CreateShotCommand(context, SCENE_ID, longDialogue));

        verify(shots, never()).save(any());
        assertEquals(List.of(shot, secondShot), scene.getShots(), "a rejected shot must not stay in the scene");
    }

    @Test
    void updateChangesTheFieldsAndKeepsTheFrame() {
        shot.setFrameImage("shot-100.png");

        Shot updated = new UpdateShotCommand(context, SHOT_ID, data(9, 20)).execute();

        verify(shots).save(shot);
        assertSame(shot, updated);
        assertEquals("1.9", updated.getCode());
        assertEquals(20, updated.getDurationSeconds());
        assertEquals("shot-100.png", updated.getFrameImage());
        verifyNoInteractions(frames);
    }

    @Test
    void updateKeepsTheNumberWhenNoneIsSent() {
        assertEquals(1, new UpdateShotCommand(context, SHOT_ID, data(null, 5)).execute().getNumber());
    }

    @Test
    void updateRejectsInvalidRequestsWithoutSaving() {
        assertNotFound("Shot with id 42 does not exist", new UpdateShotCommand(context, UNKNOWN_ID, data(1, 5)));
        assertBadRequest("Shot data is required", new UpdateShotCommand(context, SHOT_ID, null));
        assertBadRequest("Shot number 2 already exists in this scene",
                new UpdateShotCommand(context, SHOT_ID, data(2, 5)));
        verify(shots, never()).save(any());
    }

    @Test
    void deleteRemovesTheFrameOnlyAfterTheShot() {
        shot.setFrameImage("shot-100.png");

        new DeleteShotCommand(context, SHOT_ID).execute();

        InOrder order = inOrder(shots, frames);
        order.verify(shots).deleteById(SHOT_ID);
        order.verify(frames).delete("shot-100.png");
        assertEquals(List.of(secondShot), scene.getShots());
    }

    @Test
    void whenTheDatabaseDeleteFailsTheFrameIsKept() {
        shot.setFrameImage("shot-100.png");
        doThrow(new IllegalStateException("database down")).when(shots).deleteById(SHOT_ID);

        assertThrows(IllegalStateException.class, () -> new DeleteShotCommand(context, SHOT_ID).execute());
        verifyNoInteractions(frames);
    }

    @Test
    void getReturnsTheStoredShots() {
        assertSame(shot, new GetShotByIdCommand(context, SHOT_ID).execute());
        assertEquals(List.of(shot, secondShot), new GetShotsOfSceneCommand(context, SCENE_ID).execute());
        assertNotFound("Shot with id 42 does not exist", new GetShotByIdCommand(context, UNKNOWN_ID));
        assertNotFound("Scene with id 42 does not exist", new GetShotsOfSceneCommand(context, UNKNOWN_ID));
    }
}
