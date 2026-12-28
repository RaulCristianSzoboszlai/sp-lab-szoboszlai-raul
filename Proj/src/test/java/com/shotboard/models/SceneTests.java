package com.shotboard.models;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@Tag("unit")
class SceneTests {

    @Test
    void theLabelHasTheNumberTheTitleAndTheTimeOfDayWhenKnown() {
        Scene scene = new Scene(1, "Train station");
        assertEquals("Scene 1: Train station", scene.getLabel());
        scene.setTimeOfDay(TimeOfDay.NIGHT);
        assertEquals("Scene 1: Train station (Night)", scene.getLabel());
        scene.setTimeOfDay(TimeOfDay.DAY);
        assertEquals("Scene 1: Train station (Day)", scene.getLabel());
    }

    @Test
    void addShotKeepsBothSidesInSync() {
        Scene scene = new Scene(1, "Train station");
        scene.setId(10L);
        Shot shot = new Shot(1, "Wide", CameraAngle.WIDE, 8, null);
        assertNull(shot.getSceneId());

        scene.addShot(shot);

        assertSame(scene, shot.getScene());
        assertEquals(10L, shot.getSceneId());
        assertEquals(1, scene.getShotCount());
        assertEquals(List.of(shot), scene.getChildren());

        scene.removeShot(shot);
        assertEquals(0, scene.getShotCount());
    }
}
