package com.shotboard.models;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@Tag("unit")
class ShotTests {

    private final Shot shot = new Shot(2, "Close-up on character's face", CameraAngle.CLOSE_UP, 4, "Gara de Nord");

    @Test
    void theCodeFollowsTheNumberOfTheScene() {
        assertEquals("2", shot.getCode());
        Scene scene = new Scene(1, "Train station");
        scene.addShot(shot);
        assertEquals("1.2", shot.getCode());
        assertEquals("Shot 1.2: Close-up on character's face", shot.getLabel());

        scene.setNumber(5);
        assertEquals("5.2", shot.getCode());
    }

    @Test
    void theFrameUrlExistsOnlyForASavedShotWithAFrame() {
        shot.setId(12L);
        assertFalse(shot.hasFrame());
        assertNull(shot.getFrameUrl());

        shot.setFrameImage("shot-12.png");
        assertTrue(shot.hasFrame());
        assertEquals("/api/shots/12/frame", shot.getFrameUrl());

        shot.setId(null);
        assertNull(shot.getFrameUrl());
    }

    @Test
    void aShotIsALeaf() {
        assertTrue(shot.getChildren().isEmpty());
    }
}
