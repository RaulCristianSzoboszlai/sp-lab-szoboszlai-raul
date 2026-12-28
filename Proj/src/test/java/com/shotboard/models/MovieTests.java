package com.shotboard.models;

import com.shotboard.visitor.StoryVisitor;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;

@Tag("unit")
class MovieTests {

    @Test
    void addSceneKeepsBothSidesInSync() {
        Movie movie = new Movie("The Last Train");
        movie.setId(1L);
        Scene scene = new Scene(1, "Train station");
        assertNull(scene.getMovieId());

        movie.addScene(scene);

        assertSame(movie, scene.getMovie());
        assertEquals(1L, scene.getMovieId());
        assertEquals(1, movie.getSceneCount());
        assertEquals(List.of(scene), movie.getChildren());

        movie.removeScene(scene);
        assertEquals(0, movie.getSceneCount());
    }

    @Test
    void theLabelIsTheTitle() {
        assertEquals("The Last Train", new Movie("The Last Train").getLabel());
    }

    @Test
    void acceptVisitsEveryParentBeforeItsChildren() {
        Movie movie = new Movie("The Last Train");
        Scene first = new Scene(1, "Train station");
        Scene second = new Scene(2, "Inside the train");
        Shot shot = new Shot(1, "Wide", CameraAngle.WIDE, 8, null);
        movie.addScene(first);
        movie.addScene(second);
        first.addShot(shot);
        StoryVisitor visitor = mock(StoryVisitor.class);

        movie.accept(visitor);

        InOrder order = inOrder(visitor);
        order.verify(visitor).visit(movie);
        order.verify(visitor).visit(first);
        order.verify(visitor).visit(shot);
        order.verify(visitor).visit(second);
        order.verifyNoMoreInteractions();
    }
}
