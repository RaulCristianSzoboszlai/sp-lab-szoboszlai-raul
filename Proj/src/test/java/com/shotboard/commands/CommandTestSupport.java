package com.shotboard.commands;

import com.shotboard.controllers.BadRequestException;
import com.shotboard.controllers.NotFoundException;
import com.shotboard.models.Movie;
import com.shotboard.models.Scene;
import com.shotboard.models.Shot;
import com.shotboard.persistence.ChildCrudRepository;
import com.shotboard.persistence.CrudRepository;
import com.shotboard.storage.FrameStorage;
import com.shotboard.strategy.GroupByLocationStrategy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;

/**
 * Base of the unit tests of the commands: a {@link CommandContext} whose repositories and frame storage are Mockito
 * mocks, and an example tree (movie 1 -> scene 10 -> shots 100 and 101). The tests check which operations a command
 * asks for, and in which order; {@link CommandsTests} checks the results with in-memory repositories.
 */
@Tag("unit")
@ExtendWith(MockitoExtension.class)
abstract class CommandTestSupport {

    static final long MOVIE_ID = 1;
    static final long SCENE_ID = 10;
    static final long SHOT_ID = 100;
    static final long UNKNOWN_ID = 42;

    @Mock
    CrudRepository<Movie, Long> movies;
    @Mock
    ChildCrudRepository<Scene, Long> scenes;
    @Mock
    ChildCrudRepository<Shot, Long> shots;
    @Mock
    FrameStorage frames;

    CommandContext context;
    Movie movie;
    Scene scene;
    Shot shot;
    Shot secondShot;

    @BeforeEach
    void createContextAndExampleTree() {
        context = new CommandContext(movies, scenes, shots, frames, List.of(new GroupByLocationStrategy()));

        movie = new Movie("The Last Train");
        movie.setId(MOVIE_ID);
        scene = new Scene(1, "Train station");
        scene.setId(SCENE_ID);
        movie.addScene(scene);
        shot = new Shot(1, "Wide shot of empty platform", null, 8, "Gara de Nord");
        shot.setId(SHOT_ID);
        scene.addShot(shot);
        secondShot = new Shot(2, "Close-up on character's face", null, 4, null);
        secondShot.setId(SHOT_ID + 1);
        scene.addShot(secondShot);

        // lenient: a test does not use all of them
        lenient().when(movies.findById(MOVIE_ID)).thenReturn(Optional.of(movie));
        lenient().when(scenes.findById(SCENE_ID)).thenReturn(Optional.of(scene));
        lenient().when(shots.findById(SHOT_ID)).thenReturn(Optional.of(shot));
        lenient().when(scenes.findAllByParentId(MOVIE_ID)).thenReturn(List.of(scene));
        lenient().when(shots.findAllByParentId(SCENE_ID)).thenReturn(List.of(shot, secondShot));
        // like the real adapters, save returns the element it was given
        lenient().when(movies.save(any())).thenAnswer(call -> call.getArgument(0));
        lenient().when(scenes.save(any())).thenAnswer(call -> call.getArgument(0));
        lenient().when(shots.save(any())).thenAnswer(call -> call.getArgument(0));
    }

    static void assertBadRequest(String message, Command<?> command) {
        assertEquals(message, assertThrows(BadRequestException.class, command::execute).getMessage());
    }

    static void assertNotFound(String message, Command<?> command) {
        assertEquals(message, assertThrows(NotFoundException.class, command::execute).getMessage());
    }
}
