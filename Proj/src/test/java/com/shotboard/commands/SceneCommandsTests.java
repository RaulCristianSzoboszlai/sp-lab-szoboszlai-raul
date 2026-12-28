package com.shotboard.commands;

import com.shotboard.models.Scene;
import com.shotboard.models.TimeOfDay;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit tests of the commands on scenes.
 */
class SceneCommandsTests extends CommandTestSupport {

    @Test
    void createAddsTheSceneToTheMovieWithTheNextNumber() {
        Scene data = new Scene(null, " Inside the train ");
        data.setTimeOfDay(TimeOfDay.NIGHT);
        data.setDescription(" ");

        Scene created = new CreateSceneCommand(context, MOVIE_ID, data).execute();

        verify(scenes).save(created);
        assertEquals(2, created.getNumber());
        assertEquals("Inside the train", created.getTitle());
        assertEquals(TimeOfDay.NIGHT, created.getTimeOfDay());
        assertNull(created.getDescription());
        assertSame(movie, created.getMovie());
        assertEquals(List.of(scene, created), movie.getScenes());
    }

    @Test
    void createRejectsInvalidRequestsWithoutSaving() {
        assertNotFound("Movie with id 42 does not exist",
                new CreateSceneCommand(context, UNKNOWN_ID, new Scene(null, "Scene")));
        assertBadRequest("Scene data is required", new CreateSceneCommand(context, MOVIE_ID, null));
        assertBadRequest("Title is required", new CreateSceneCommand(context, MOVIE_ID, new Scene(null, " ")));
        assertBadRequest("Title must have at most 255 characters",
                new CreateSceneCommand(context, MOVIE_ID, new Scene(null, "x".repeat(256))));
        assertBadRequest("Scene number 1 already exists in this movie",
                new CreateSceneCommand(context, MOVIE_ID, new Scene(1, "Duplicate")));

        verify(scenes, never()).save(any());
        assertEquals(List.of(scene), movie.getScenes(), "a rejected scene must not stay in the movie");
    }

    @Test
    void updateChangesTheFieldsAndTheNumber() {
        Scene updated = new UpdateSceneCommand(context, SCENE_ID, new Scene(7, "Empty station")).execute();

        verify(scenes).save(scene);
        assertSame(scene, updated);
        assertEquals(7, updated.getNumber());
        assertEquals("Empty station", updated.getTitle());
        assertEquals("7.1", shot.getCode());
    }

    @Test
    void updateKeepsTheNumberWhenNoneOrTheSameIsSent() {
        assertEquals(1, new UpdateSceneCommand(context, SCENE_ID, new Scene(null, "A")).execute().getNumber());
        assertEquals(1, new UpdateSceneCommand(context, SCENE_ID, new Scene(1, "B")).execute().getNumber());
    }

    @Test
    void updateRejectsInvalidRequestsWithoutSaving() {
        Scene other = new Scene(2, "Inside the train");
        other.setId(11L);
        when(scenes.findAllByParentId(MOVIE_ID)).thenReturn(List.of(scene, other));

        assertNotFound("Scene with id 42 does not exist", new UpdateSceneCommand(context, UNKNOWN_ID, new Scene(1, "A")));
        assertBadRequest("Scene data is required", new UpdateSceneCommand(context, SCENE_ID, null));
        assertBadRequest("Scene number 2 already exists in this movie",
                new UpdateSceneCommand(context, SCENE_ID, new Scene(2, "A")));
        assertBadRequest("Scene number must be a positive number",
                new UpdateSceneCommand(context, SCENE_ID, new Scene(0, "A")));
        verify(scenes, never()).save(any());
    }

    @Test
    void deleteRemovesTheFramesOnlyAfterTheScene() {
        shot.setFrameImage("shot-100.png");

        new DeleteSceneCommand(context, SCENE_ID).execute();

        InOrder order = inOrder(scenes, frames);
        order.verify(scenes).deleteById(SCENE_ID);
        order.verify(frames).delete("shot-100.png");
        verifyNoMoreInteractions(frames); // the second shot has no frame
        assertTrue(movie.getScenes().isEmpty());
    }

    @Test
    void whenTheDatabaseDeleteFailsTheFramesAreKept() {
        shot.setFrameImage("shot-100.png");
        doThrow(new IllegalStateException("database down")).when(scenes).deleteById(SCENE_ID);

        assertThrows(IllegalStateException.class, () -> new DeleteSceneCommand(context, SCENE_ID).execute());
        verifyNoInteractions(frames);
    }

    @Test
    void getReturnsTheStoredScenes() {
        assertSame(scene, new GetSceneByIdCommand(context, SCENE_ID).execute());
        assertEquals(List.of(scene), new GetScenesOfMovieCommand(context, MOVIE_ID).execute());
        assertNotFound("Scene with id 42 does not exist", new GetSceneByIdCommand(context, UNKNOWN_ID));
    }

    @Test
    void theScenesOfAnUnknownMovieAreNotFoundInsteadOfAnEmptyList() {
        assertNotFound("Movie with id 42 does not exist", new GetScenesOfMovieCommand(context, UNKNOWN_ID));
        verifyNoInteractions(scenes);
    }
}
