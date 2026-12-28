package com.shotboard.persistence;

import com.shotboard.models.Movie;
import com.shotboard.models.Scene;
import com.shotboard.models.Shot;
import com.shotboard.persistence.mongo.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit tests of the three adapters (Adapter pattern) with mock Spring Data repositories (the adaptees): insert or
 * replace, the cascades that JPA used to do, and the order of the operations.
 */
@Tag("unit")
@ExtendWith(MockitoExtension.class)
class RepositoryAdaptersTests {

    @Mock
    private MongoMoviesRepository mongoMovies;
    @Mock
    private MongoScenesRepository mongoScenes;
    @Mock
    private MongoShotsRepository mongoShots;
    @Mock
    private SequenceGenerator sequence;
    @Mock
    private StoryboardAssembler assembler;

    private MoviesRepositoryAdapter movies;
    private ScenesRepositoryAdapter scenes;
    private ShotsRepositoryAdapter shots;

    @BeforeEach
    void createAdapters() {
        shots = new ShotsRepositoryAdapter(mongoShots, sequence, assembler);
        scenes = new ScenesRepositoryAdapter(mongoScenes, mongoShots, sequence, assembler, shots);
        movies = new MoviesRepositoryAdapter(mongoMovies, mongoScenes, mongoShots, sequence, assembler, scenes);
    }

    private static Movie movie(Long id) {
        Movie movie = new Movie("The Last Train");
        movie.setId(id);
        return movie;
    }

    private static Scene scene(Long id, int number, Movie movie) {
        Scene scene = new Scene(number, "Scene " + number);
        scene.setId(id);
        movie.addScene(scene);
        return scene;
    }

    private static Shot shot(Long id, int number, Scene scene) {
        Shot shot = new Shot(number, "Shot " + number, null, 5, null);
        shot.setId(id);
        scene.addShot(shot);
        return shot;
    }

    private static SceneDocument sceneDocument(long id) {
        SceneDocument document = new SceneDocument();
        document.setId(id);
        return document;
    }

    @Test
    void savingANewTreeInsertsEveryElementWithItsOwnIdAndTheIdOfItsParent() {
        Movie movie = movie(null);
        Scene scene = scene(null, 1, movie);
        Shot shot = shot(null, 1, scene);
        when(sequence.next("movies")).thenReturn(1L);
        when(sequence.next("scenes")).thenReturn(10L);
        when(sequence.next("shots")).thenReturn(100L);

        assertSame(movie, movies.save(movie));

        assertEquals(1L, movie.getId());
        assertEquals(10L, scene.getId());
        assertEquals(100L, shot.getId());
        ArgumentCaptor<SceneDocument> sceneDocument = ArgumentCaptor.forClass(SceneDocument.class);
        ArgumentCaptor<ShotDocument> shotDocument = ArgumentCaptor.forClass(ShotDocument.class);
        InOrder order = inOrder(mongoMovies, mongoScenes, mongoShots);
        order.verify(mongoMovies).insert(any(MovieDocument.class));
        order.verify(mongoScenes).insert(sceneDocument.capture());
        order.verify(mongoShots).insert(shotDocument.capture());
        assertEquals(1L, sceneDocument.getValue().getMovieId());
        assertEquals(10L, shotDocument.getValue().getSceneId());
    }

    @Test
    void savingAnExistingElementReplacesOnlyItsOwnDocument() {
        Movie movie = movie(1L);
        Scene scene = scene(10L, 1, movie);
        Shot shot = shot(100L, 1, scene);

        movies.save(movie);
        verify(mongoMovies).save(any(MovieDocument.class));
        verifyNoInteractions(mongoScenes, mongoShots);

        scenes.save(scene);
        verify(mongoScenes).save(any(SceneDocument.class));
        verifyNoInteractions(mongoShots);

        shots.save(shot);
        verify(mongoShots).save(any(ShotDocument.class));
        verifyNoInteractions(sequence);
    }

    @Test
    void savingAnExistingParentInsertsOnlyItsNewChildren() {
        Movie movie = movie(1L);
        scene(10L, 1, movie);
        Scene added = scene(null, 2, movie);
        when(sequence.next("scenes")).thenReturn(11L);

        movies.save(movie);

        assertEquals(11L, added.getId());
        verify(mongoScenes).insert(any(SceneDocument.class));
        verifyNoMoreInteractions(mongoScenes);
    }

    @Test
    void deletingAMovieDeletesTheMovieFirstThenItsShotsAndScenes() {
        when(mongoScenes.findByMovieId(1L)).thenReturn(List.of(sceneDocument(10), sceneDocument(11)));

        movies.deleteById(1L);

        InOrder order = inOrder(mongoMovies, mongoScenes, mongoShots);
        order.verify(mongoMovies).deleteById(1L);
        order.verify(mongoShots).deleteBySceneIdIn(List.of(10L, 11L));
        order.verify(mongoScenes).deleteByMovieId(1L);
    }

    @Test
    void deletingAMovieWithoutScenesDoesNotTouchTheShots() {
        when(mongoScenes.findByMovieId(1L)).thenReturn(List.of());

        movies.deleteById(1L);

        verify(mongoMovies).deleteById(1L);
        verifyNoInteractions(mongoShots);
    }

    @Test
    void deletingASceneDeletesItsShotsAfterIt() {
        scenes.deleteById(10L);

        InOrder order = inOrder(mongoScenes, mongoShots);
        order.verify(mongoScenes).deleteById(10L);
        order.verify(mongoShots).deleteBySceneId(10L);
    }

    @Test
    void deletingAShotDeletesOnlyItsDocument() {
        shots.deleteById(100L);

        verify(mongoShots).deleteById(100L);
        verifyNoMoreInteractions(mongoShots);
        verifyNoInteractions(mongoScenes, mongoMovies);
    }

    @Test
    void findAllReturnsTheElementsOfEveryMovieOrderedById() {
        Movie first = movie(1L);
        Movie second = movie(2L);
        Scene late = scene(12L, 1, first);
        Scene early = scene(11L, 1, second);
        Shot lateShot = shot(102L, 1, late);
        Shot earlyShot = shot(101L, 1, early);
        when(assembler.loadAllMovies()).thenReturn(List.of(first, second));

        assertEquals(List.of(first, second), movies.findAll());
        assertEquals(List.of(early, late), scenes.findAll());
        assertEquals(List.of(earlyShot, lateShot), shots.findAll());
    }

    @Test
    void theChildrenOfAParentKeepTheOrderOfTheAssembler() {
        Movie movie = movie(1L);
        Scene one = scene(12L, 1, movie);
        Scene two = scene(11L, 2, movie);
        Shot shot = shot(100L, 1, one);
        when(assembler.loadMovie(1L)).thenReturn(Optional.of(movie));
        when(assembler.loadScene(12L)).thenReturn(Optional.of(one));

        List<Scene> children = scenes.findAllByParentId(1L);
        assertEquals(List.of(one, two), children);
        assertEquals(List.of(shot), shots.findAllByParentId(12L));

        // a copy: changing the result does not change the tree
        children.clear();
        assertEquals(2, movie.getSceneCount());
    }

    @Test
    void anUnknownParentHasNoChildren() {
        when(assembler.loadMovie(42L)).thenReturn(Optional.empty());
        when(assembler.loadScene(42L)).thenReturn(Optional.empty());

        assertTrue(scenes.findAllByParentId(42L).isEmpty());
        assertTrue(shots.findAllByParentId(42L).isEmpty());
    }

    @Test
    void findByIdAndExistsByIdAgree() {
        Movie movie = movie(1L);
        Scene scene = scene(10L, 1, movie);
        Shot shot = shot(100L, 1, scene);
        when(assembler.loadMovie(1L)).thenReturn(Optional.of(movie));
        when(assembler.loadScene(10L)).thenReturn(Optional.of(scene));
        when(assembler.loadShot(100L)).thenReturn(Optional.of(shot));
        when(assembler.loadScene(42L)).thenReturn(Optional.empty());
        when(assembler.loadShot(42L)).thenReturn(Optional.empty());
        when(mongoMovies.existsById(1L)).thenReturn(true);

        assertSame(movie, movies.findById(1L).orElseThrow());
        assertSame(scene, scenes.findById(10L).orElseThrow());
        assertSame(shot, shots.findById(100L).orElseThrow());
        assertTrue(movies.existsById(1L) && scenes.existsById(10L) && shots.existsById(100L));
        assertFalse(movies.existsById(42L) || scenes.existsById(42L) || shots.existsById(42L));
    }
}
