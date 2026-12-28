package com.shotboard.visitor;

import com.shotboard.dto.TreeNode;
import com.shotboard.models.*;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests of the Composite + Visitor structure, on entities built in memory (no database).
 */
@Tag("unit")
class TreeBuilderVisitorTests {

    private static Movie exampleMovie() {
        Movie movie = new Movie("The Last Train");
        movie.setId(1L);
        Scene station = new Scene(1, "Train station");
        station.setId(10L);
        station.setTimeOfDay(TimeOfDay.NIGHT);
        movie.addScene(station);
        Shot platform = new Shot(1, "Wide shot of empty platform", CameraAngle.WIDE, 8, "Gara de Nord");
        platform.setId(100L);
        station.addShot(platform);
        Shot face = new Shot(2, "Close-up on character's face", CameraAngle.CLOSE_UP, 4, "Gara de Nord");
        face.setId(101L);
        face.setFrameImage("shot-101.png");
        station.addShot(face);
        Scene train = new Scene(2, "Inside the train"); // no time of day
        train.setId(11L);
        movie.addScene(train);
        return movie;
    }

    @Test
    void acceptVisitsTheTreeInPreOrder() {
        List<String> visited = new ArrayList<>();
        exampleMovie().accept(new StoryVisitor() {
            @Override
            public void visit(Movie movie) {
                visited.add(movie.getLabel());
            }

            @Override
            public void visit(Scene scene) {
                visited.add(scene.getLabel());
            }

            @Override
            public void visit(Shot shot) {
                visited.add(shot.getLabel());
            }
        });

        assertEquals(List.of(
                "The Last Train",
                "Scene 1: Train station (Night)",
                "Shot 1.1: Wide shot of empty platform",
                "Shot 1.2: Close-up on character's face",
                "Scene 2: Inside the train"), visited);
    }

    @Test
    void treeBuilderNestsScenesAndShots() {
        TreeBuilderVisitor visitor = new TreeBuilderVisitor();
        exampleMovie().accept(visitor);
        TreeNode tree = visitor.getTree();

        assertEquals("movie", tree.type());
        assertEquals(2, tree.children().size());

        TreeNode station = tree.children().get(0);
        assertEquals("scene", station.type());
        assertEquals(10L, station.id());
        assertEquals("Night", station.details().get("timeOfDayLabel"));
        assertEquals(2, station.children().size());

        TreeNode face = station.children().get(1);
        assertEquals("shot", face.type());
        assertEquals("1.2", face.details().get("code"));
        assertEquals("Close-up", face.details().get("cameraAngleLabel"));
        assertEquals("/api/shots/101/frame", face.details().get("frameUrl"));
        assertTrue(face.children().isEmpty());

        TreeNode train = tree.children().get(1);
        assertNull(train.details().get("timeOfDay"));
        assertTrue(train.children().isEmpty());
    }

    @Test
    void shotIsALeafOfTheComposite() {
        Shot shot = new Shot(1, "Insert", CameraAngle.EXTREME_CLOSE_UP, 2, null);
        assertTrue(shot.getChildren().isEmpty());
    }
}
