package com.shotboard.persistence.mongo;

import com.shotboard.models.Movie;
import com.shotboard.models.Scene;
import com.shotboard.models.Shot;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * Unit tests of the reconstruction of the tree Movie -> Scene -> Shot from flat documents (mock repositories).
 */
@Tag("unit")
@ExtendWith(MockitoExtension.class)
class StoryboardAssemblerTests {

    @Mock
    private MongoMoviesRepository movies;
    @Mock
    private MongoScenesRepository scenes;
    @Mock
    private MongoShotsRepository shots;
    @InjectMocks
    private StoryboardAssembler assembler;

    private static MovieDocument movie(long id, String title) {
        MovieDocument document = new MovieDocument();
        document.setId(id);
        document.setTitle(title);
        return document;
    }

    private static SceneDocument scene(long id, long movieId, int number) {
        SceneDocument document = new SceneDocument();
        document.setId(id);
        document.setMovieId(movieId);
        document.setNumber(number);
        document.setTitle("Scene " + id);
        return document;
    }

    private static ShotDocument shot(long id, long sceneId, int number) {
        ShotDocument document = new ShotDocument();
        document.setId(id);
        document.setSceneId(sceneId);
        document.setNumber(number);
        document.setDescription("Shot " + id);
        return document;
    }

    /**
     * Movie 1 with the scenes 11 (number 1) and 10 (number 2), and the shots 100 and 101 in scene 10.
     */
    private void storeMovieOne() {
        when(movies.findById(1L)).thenReturn(Optional.of(movie(1, "The Last Train")));
        when(scenes.findByMovieIdInOrderByNumberAsc(Set.of(1L))).thenReturn(List.of(scene(11, 1, 1), scene(10, 1, 2)));
        when(shots.findBySceneIdInOrderByNumberAsc(Set.of(10L, 11L))).thenReturn(List.of(shot(100, 10, 1), shot(101, 10, 2)));
    }

    @Test
    void aMovieIsLoadedWithItsScenesAndShotsLinkedBothWays() {
        storeMovieOne();

        Movie movie = assembler.loadMovie(1L).orElseThrow();

        assertEquals("The Last Train", movie.getTitle());
        assertEquals(List.of(11L, 10L), movie.getScenes().stream().map(Scene::getId).toList());
        Scene second = movie.getScenes().get(1);
        assertSame(movie, second.getMovie());
        assertEquals(List.of("2.1", "2.2"), second.getShots().stream().map(Shot::getCode).toList());
        assertSame(second, second.getShots().getFirst().getScene());
        assertEquals(0, movie.getScenes().getFirst().getShotCount());
    }

    @Test
    void allTheMoviesAreLoadedWithThreeQueries() {
        when(movies.findAll(Sort.by("id"))).thenReturn(List.of(movie(1, "A"), movie(2, "B"), movie(3, "Empty")));
        when(scenes.findByMovieIdInOrderByNumberAsc(Set.of(1L, 2L, 3L)))
                .thenReturn(List.of(scene(20, 2, 1), scene(10, 1, 1)));
        when(shots.findBySceneIdInOrderByNumberAsc(Set.of(10L, 20L))).thenReturn(List.of(shot(200, 20, 1)));

        List<Movie> loaded = assembler.loadAllMovies();

        assertEquals(List.of("A", "B", "Empty"), loaded.stream().map(Movie::getTitle).toList());
        assertEquals(List.of(1, 1, 0), loaded.stream().map(Movie::getSceneCount).toList());
        assertEquals(200L, loaded.get(1).getScenes().getFirst().getShots().getFirst().getId());
        verify(movies).findAll(Sort.by("id"));
        verifyNoMoreInteractions(movies, scenes, shots);
    }

    @Test
    void nothingMoreIsAskedWhenThereAreNoMoviesOrNoScenes() {
        when(movies.findAll(Sort.by("id"))).thenReturn(List.of());
        assertTrue(assembler.loadAllMovies().isEmpty());
        verifyNoInteractions(scenes, shots);

        when(movies.findById(3L)).thenReturn(Optional.of(movie(3, "Empty")));
        assertTrue(assembler.loadMovie(3L).orElseThrow().getScenes().isEmpty());
        verifyNoInteractions(shots);
    }

    @Test
    void aSceneAndAShotAreLoadedInsideTheTreeOfTheirMovie() {
        storeMovieOne();
        when(scenes.findById(10L)).thenReturn(Optional.of(scene(10, 1, 2)));
        when(shots.findById(101L)).thenReturn(Optional.of(shot(101, 10, 2)));

        Scene scene = assembler.loadScene(10L).orElseThrow();
        assertEquals(2, scene.getMovie().getSceneCount());

        Shot shot = assembler.loadShot(101L).orElseThrow();
        assertEquals("2.2", shot.getCode());
        assertEquals("The Last Train", shot.getScene().getMovie().getTitle());
    }

    @Test
    void unknownIdsAndOrphansAreEmpty() {
        assertTrue(assembler.loadMovie(42L).isEmpty());
        assertTrue(assembler.loadScene(42L).isEmpty());
        assertTrue(assembler.loadShot(42L).isEmpty());

        // left behind by a delete that failed half-way: their movie no longer exists
        when(scenes.findById(50L)).thenReturn(Optional.of(scene(50, 5, 1)));
        when(shots.findById(500L)).thenReturn(Optional.of(shot(500, 50, 1)));
        assertTrue(assembler.loadScene(50L).isEmpty());
        assertTrue(assembler.loadShot(500L).isEmpty());
    }
}
