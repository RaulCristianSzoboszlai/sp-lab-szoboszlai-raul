package com.shotboard.commands;

import com.shotboard.controllers.BadRequestException;
import com.shotboard.controllers.NotFoundException;
import com.shotboard.dto.MovieSummary;
import com.shotboard.models.CameraAngle;
import com.shotboard.models.Movie;
import com.shotboard.models.Scene;
import com.shotboard.models.Shot;
import com.shotboard.models.TimeOfDay;
import com.shotboard.persistence.ChildCrudRepository;
import com.shotboard.storage.FrameStorage;
import com.shotboard.strategy.GroupByCameraAngleStrategy;
import com.shotboard.strategy.GroupByLocationStrategy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.gridfs.GridFsCriteria;
import org.springframework.data.mongodb.gridfs.GridFsOperations;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/**
 * Unit tests of the commands (Command pattern) against in-memory fake repositories:
 * thanks to the Adapter pattern the commands depend only on the {@code CrudRepository} target interfaces,
 * so they run here without Spring and without a database.
 */
@Tag("unit")
class CommandsTests {

    /**
     * In-memory implementation of the repository target interfaces; assigns ids on the first save.
     */
    private static class FakeRepository<T> implements ChildCrudRepository<T, Long> {

        private final Map<Long, T> rows = new LinkedHashMap<>();
        private final Function<T, Long> idOf;
        private final BiConsumer<T, Long> setId;
        private final Function<T, Long> parentIdOf;
        private final Function<T, Integer> numberOf;
        private long nextId = 1;

        FakeRepository(Function<T, Long> idOf, BiConsumer<T, Long> setId,
                       Function<T, Long> parentIdOf, Function<T, Integer> numberOf) {
            this.idOf = idOf;
            this.setId = setId;
            this.parentIdOf = parentIdOf;
            this.numberOf = numberOf;
        }

        @Override
        public List<T> findAll() {
            return new ArrayList<>(rows.values());
        }

        @Override
        public Optional<T> findById(Long id) {
            return Optional.ofNullable(rows.get(id));
        }

        @Override
        public T save(T entity) {
            if (idOf.apply(entity) == null) {
                setId.accept(entity, nextId++);
            }
            rows.put(idOf.apply(entity), entity);
            return entity;
        }

        @Override
        public boolean existsById(Long id) {
            return rows.containsKey(id);
        }

        @Override
        public void deleteById(Long id) {
            rows.remove(id);
        }

        @Override
        public List<T> findAllByParentId(Long parentId) {
            return rows.values().stream()
                    .filter(row -> Objects.equals(parentIdOf.apply(row), parentId))
                    .sorted(Comparator.comparing(numberOf))
                    .toList();
        }
    }

    private GridFsOperations gridFs;
    private FakeRepository<Movie> movies;
    private FakeRepository<Scene> scenes;
    private FakeRepository<Shot> shots;
    private CommandContext context;

    @BeforeEach
    void setUp() {
        gridFs = mock(GridFsOperations.class);
        movies = new FakeRepository<>(Movie::getId, Movie::setId, movie -> null, movie -> 0);
        scenes = new FakeRepository<>(Scene::getId, Scene::setId, Scene::getMovieId, Scene::getNumber);
        shots = new FakeRepository<>(Shot::getId, Shot::setId, Shot::getSceneId, Shot::getNumber);
        context = new CommandContext(movies, scenes, shots, new FrameStorage(gridFs),
                List.of(new GroupByLocationStrategy(), new GroupByCameraAngleStrategy()));
    }

    private Movie createMovie(String title) {
        return new CreateMovieCommand(context, new Movie(title)).execute();
    }

    private Scene createScene(Movie movie, Integer number, String title) {
        return new CreateSceneCommand(context, movie.getId(), new Scene(number, title)).execute();
    }

    private Shot createShot(Scene scene, String description, CameraAngle angle, int seconds, String location) {
        return new CreateShotCommand(context, scene.getId(),
                new Shot(null, description, angle, seconds, location)).execute();
    }

    @Test
    void createMovieTrimsTheFieldsAndRejectsABlankTitle() {
        Movie data = new Movie("  The Last Train  ");
        data.setGenre("   ");
        Movie created = new CreateMovieCommand(context, data).execute();

        assertNotNull(created.getId());
        assertEquals("The Last Train", created.getTitle());
        assertNull(created.getGenre());
        assertEquals(List.of(created), new GetAllMoviesCommand(context).execute());

        BadRequestException error = assertThrows(BadRequestException.class,
                () -> new CreateMovieCommand(context, new Movie(" ")).execute());
        assertEquals("Title is required", error.getMessage());
    }

    @Test
    void unknownIdsThrowNotFound() {
        assertThrows(NotFoundException.class, () -> new GetMovieByIdCommand(context, 42L).execute());
        assertThrows(NotFoundException.class, () -> new GetSceneByIdCommand(context, 42L).execute());
        assertThrows(NotFoundException.class, () -> new GetShotByIdCommand(context, 42L).execute());
        assertThrows(NotFoundException.class,
                () -> new CreateSceneCommand(context, 42L, new Scene(null, "Scene")).execute());
        assertThrows(NotFoundException.class, () -> new DeleteMovieCommand(context, 42L).execute());
    }

    @Test
    void scenesAreNumberedAutomaticallyAndDuplicateNumbersAreRejected() {
        Movie movie = createMovie("The Last Train");
        assertEquals(1, createScene(movie, null, "Train station").getNumber());
        assertEquals(5, createScene(movie, 5, "Flashback").getNumber());
        assertEquals(6, createScene(movie, null, "Inside the train").getNumber()); // last + 1

        assertThrows(BadRequestException.class, () -> createScene(movie, 5, "Duplicate"));
        assertEquals(List.of(1, 5, 6), new GetScenesOfMovieCommand(context, movie.getId()).execute()
                .stream().map(Scene::getNumber).toList());
    }

    @Test
    void updatingASceneWithoutANumberKeepsItsNumber() {
        Movie movie = createMovie("The Last Train");
        Scene scene = createScene(movie, 3, "Train station");
        Scene data = new Scene(null, "Train station at night");
        data.setTimeOfDay(TimeOfDay.NIGHT);

        Scene updated = new UpdateSceneCommand(context, scene.getId(), data).execute();

        assertEquals(3, updated.getNumber());
        assertEquals("Train station at night", updated.getTitle());
        assertEquals(TimeOfDay.NIGHT, updated.getTimeOfDay());
    }

    @Test
    void shotDurationMustBePositiveAndAtMostOneDay() {
        Scene scene = createScene(createMovie("The Last Train"), null, "Train station");

        assertThrows(BadRequestException.class, () -> createShot(scene, "Wide", CameraAngle.WIDE, 0, null));
        assertThrows(BadRequestException.class,
                () -> createShot(scene, "Wide", CameraAngle.WIDE, ShotFields.MAX_DURATION_SECONDS + 1, null));
        assertThrows(BadRequestException.class, () -> createShot(scene, "  ", CameraAngle.WIDE, 5, null));

        Shot shot = createShot(scene, "Wide shot of empty platform", CameraAngle.WIDE, 8, "Gara de Nord");
        assertEquals(1, shot.getNumber());
        assertEquals("1.1", shot.getCode());
        assertEquals(List.of(shot), new GetShotsOfSceneCommand(context, scene.getId()).execute());
    }

    @Test
    void deletingAShotAlsoDeletesItsFrameFile() {
        Scene scene = createScene(createMovie("The Last Train"), null, "Train station");
        Shot shot = createShot(scene, "Close-up on character's face", CameraAngle.CLOSE_UP, 4, "Gara de Nord");
        String frame = "shot-" + shot.getId() + ".png";
        shot.setFrameImage(frame);

        new DeleteShotCommand(context, shot.getId()).execute();

        assertFalse(shots.existsById(shot.getId()));
        assertTrue(scene.getShots().isEmpty());
        verify(gridFs).delete(Query.query(GridFsCriteria.whereFilename().is(frame)));
    }

    @Test
    void summaryCommandRunsTheVisitorWithTheInjectedStrategies() {
        Movie movie = createMovie("The Last Train");
        Scene station = createScene(movie, null, "Train station");
        createShot(station, "Wide shot of empty platform", CameraAngle.WIDE, 8, "Gara de Nord");
        createShot(station, "Close-up on character's face", CameraAngle.CLOSE_UP, 4, "Gara de Nord");

        MovieSummary summary = new GetMovieSummaryCommand(context, movie.getId()).execute();

        assertEquals(12, summary.totalRuntimeSeconds());
        assertEquals(2, summary.shotCount());
        // only the two strategies given to the context are used
        assertEquals(List.of("location", "cameraAngle"), List.copyOf(summary.groupings().keySet()));
    }
}
