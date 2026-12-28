package com.shotboard.commands;

import com.shotboard.dto.MovieSummary;
import com.shotboard.dto.TreeNode;
import com.shotboard.models.Movie;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.InOrder;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit tests of the commands on movies.
 */
class MovieCommandsTests extends CommandTestSupport {

    private static Movie data(String title) {
        Movie data = new Movie(title);
        data.setGenre(" Drama ");
        data.setDirector("  ");
        data.setDescription("A man misses the last train.");
        return data;
    }

    @Test
    void createSavesANewMovieWithTheCleanedFields() {
        Movie data = data("  Night Bus ");
        data.setId(99L); // an id sent by the client is ignored

        Movie created = new CreateMovieCommand(context, data).execute();

        verify(movies).save(created);
        assertNotSame(data, created);
        assertNull(created.getId());
        assertEquals("Night Bus", created.getTitle());
        assertEquals("Drama", created.getGenre());
        assertNull(created.getDirector());
        assertEquals("A man misses the last train.", created.getDescription());
    }

    @Test
    void createRejectsMissingDataWithoutSaving() {
        assertBadRequest("Movie data is required", new CreateMovieCommand(context, null));
        assertBadRequest("Title is required", new CreateMovieCommand(context, new Movie("  ")));
        verify(movies, never()).save(any());
    }

    @ParameterizedTest
    @CsvSource({"Title, 255", "Genre, 255", "Director, 255", "Description, 2000"})
    void theLengthOfEveryFieldIsLimited(String field, int max) {
        assertDoesNotThrow(() -> new CreateMovieCommand(context, withLength(field, max)).execute());
        verify(movies).save(any());

        assertBadRequest(field + " must have at most " + max + " characters",
                new CreateMovieCommand(context, withLength(field, max + 1)));
        verifyNoMoreInteractions(movies);
    }

    private static Movie withLength(String field, int length) {
        Movie data = new Movie("Title");
        String value = "x".repeat(length);
        switch (field) {
            case "Title" -> data.setTitle(value);
            case "Genre" -> data.setGenre(value);
            case "Director" -> data.setDirector(value);
            case "Description" -> data.setDescription(value);
            default -> throw new IllegalArgumentException(field);
        }
        return data;
    }

    @Test
    void updateChangesTheStoredMovieAndKeepsItsIdAndScenes() {
        Movie updated = new UpdateMovieCommand(context, MOVIE_ID, data("Night Bus")).execute();

        verify(movies).save(movie);
        assertSame(movie, updated);
        assertEquals(MOVIE_ID, updated.getId());
        assertEquals("Night Bus", updated.getTitle());
        assertEquals(List.of(scene), updated.getScenes());
    }

    @Test
    void updateRejectsInvalidRequestsWithoutSaving() {
        assertNotFound("Movie with id 42 does not exist", new UpdateMovieCommand(context, UNKNOWN_ID, data("Night Bus")));
        assertBadRequest("Movie data is required", new UpdateMovieCommand(context, MOVIE_ID, null));
        assertBadRequest("Title is required", new UpdateMovieCommand(context, MOVIE_ID, new Movie()));
        verify(movies, never()).save(any());
    }

    @Test
    void deleteRemovesTheFramesOnlyAfterTheMovie() {
        shot.setFrameImage("shot-100.png");
        secondShot.setFrameImage("shot-101.jpg");

        new DeleteMovieCommand(context, MOVIE_ID).execute();

        InOrder order = inOrder(movies, frames);
        order.verify(movies).deleteById(MOVIE_ID);
        order.verify(frames).delete("shot-100.png");
        order.verify(frames).delete("shot-101.jpg");
        verifyNoMoreInteractions(frames);
    }

    @Test
    void whenTheDatabaseDeleteFailsTheFramesAreKept() {
        shot.setFrameImage("shot-100.png");
        doThrow(new IllegalStateException("database down")).when(movies).deleteById(MOVIE_ID);

        assertThrows(IllegalStateException.class, () -> new DeleteMovieCommand(context, MOVIE_ID).execute());
        verifyNoInteractions(frames);
    }

    @Test
    void deleteOfAnUnknownMovieDeletesNothing() {
        assertNotFound("Movie with id 42 does not exist", new DeleteMovieCommand(context, UNKNOWN_ID));
        verify(movies, never()).deleteById(any());
        verifyNoInteractions(frames);
    }

    @Test
    void getReturnsTheStoredMovies() {
        when(movies.findAll()).thenReturn(List.of(movie));

        assertEquals(List.of(movie), new GetAllMoviesCommand(context).execute());
        assertSame(movie, new GetMovieByIdCommand(context, MOVIE_ID).execute());
        assertNotFound("Movie with id 42 does not exist", new GetMovieByIdCommand(context, UNKNOWN_ID));
    }

    @Test
    void theTreeAndTheSummaryAreComputedFromTheStoredMovie() {
        TreeNode tree = new GetMovieTreeCommand(context, MOVIE_ID).execute();
        assertEquals("The Last Train", tree.label());
        assertEquals("Scene 1: Train station", tree.children().getFirst().label());
        assertEquals(2, tree.children().getFirst().children().size());

        MovieSummary summary = new GetMovieSummaryCommand(context, MOVIE_ID).execute();
        assertEquals(12, summary.totalRuntimeSeconds());
        assertEquals(List.of("location"), List.copyOf(summary.groupings().keySet()));

        assertNotFound("Movie with id 42 does not exist", new GetMovieTreeCommand(context, UNKNOWN_ID));
        assertNotFound("Movie with id 42 does not exist", new GetMovieSummaryCommand(context, UNKNOWN_ID));
    }
}
