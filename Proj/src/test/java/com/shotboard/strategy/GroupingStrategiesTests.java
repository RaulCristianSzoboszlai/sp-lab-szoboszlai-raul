package com.shotboard.strategy;

import com.shotboard.models.CameraAngle;
import com.shotboard.models.Scene;
import com.shotboard.models.Shot;
import com.shotboard.models.TimeOfDay;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Unit tests of the concrete grouping strategies (Strategy pattern).
 */
@Tag("unit")
class GroupingStrategiesTests {

    private static Shot shot(CameraAngle angle, String location) {
        return new Shot(1, "Test shot", angle, 5, location);
    }

    @Test
    void locationIsTrimmedAndMissingValuesAreUnspecified() {
        GroupByLocationStrategy strategy = new GroupByLocationStrategy();

        assertEquals("location", strategy.name());
        assertEquals("Gara de Nord", strategy.groupKey(shot(null, "  Gara de Nord ")));
        assertEquals(ShotGroupingStrategy.UNSPECIFIED, strategy.groupKey(shot(null, "   ")));
        assertEquals(ShotGroupingStrategy.UNSPECIFIED, strategy.groupKey(shot(null, null)));
    }

    @Test
    void cameraAngleUsesTheDisplayLabel() {
        GroupByCameraAngleStrategy strategy = new GroupByCameraAngleStrategy();

        assertEquals("cameraAngle", strategy.name());
        assertEquals("Over-the-shoulder", strategy.groupKey(shot(CameraAngle.OVER_THE_SHOULDER, null)));
        assertEquals(ShotGroupingStrategy.UNSPECIFIED, strategy.groupKey(shot(null, null)));
    }

    @Test
    void timeOfDayComesFromTheScene() {
        GroupByTimeOfDayStrategy strategy = new GroupByTimeOfDayStrategy();
        Scene night = new Scene(1, "Train station");
        night.setTimeOfDay(TimeOfDay.NIGHT);
        Shot inNight = shot(CameraAngle.WIDE, null);
        night.addShot(inNight);
        Shot inUnknown = shot(CameraAngle.WIDE, null);
        new Scene(2, "Somewhere").addShot(inUnknown);

        assertEquals("timeOfDay", strategy.name());
        assertEquals("Night", strategy.groupKey(inNight));
        assertEquals(ShotGroupingStrategy.UNSPECIFIED, strategy.groupKey(inUnknown));
        assertEquals(ShotGroupingStrategy.UNSPECIFIED, strategy.groupKey(shot(CameraAngle.WIDE, null))); // no scene
    }
}
