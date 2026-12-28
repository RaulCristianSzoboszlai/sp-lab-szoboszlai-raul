package com.shotboard.commands;

import com.shotboard.controllers.BadRequestException;
import com.shotboard.models.Scene;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests of the validation helpers shared by the commands, with their boundary values.
 */
@Tag("unit")
class CommandContextTests {

    private static Scene scene(long id, int number) {
        Scene scene = new Scene(number, "Scene");
        scene.setId(id);
        return scene;
    }

    private static int resolve(List<Scene> siblings, Integer requested, Long selfId) {
        return CommandContext.resolveNumber(siblings, Scene::getNumber, Scene::getId, requested, selfId, "Scene", "movie");
    }

    @ParameterizedTest
    @CsvSource(nullValues = "NULL", value = {
            "NULL,        NULL",
            "'',          NULL",
            "'   ',       NULL",
            "'\t\n',      NULL",
            "Drama,       Drama",
            "'  Drama  ', Drama",
            "' a  b ',    'a  b'"
    })
    void cleanTrimsAndTurnsBlankIntoNull(String value, String expected) {
        assertEquals(expected, CommandContext.clean(value));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", " ", "\t"})
    void requireTextRejectsMissingText(String value) {
        BadRequestException error = assertThrows(BadRequestException.class,
                () -> CommandContext.requireText(value, "Title"));
        assertEquals("Title is required", error.getMessage());
    }

    @Test
    void requireTextReturnsTheTrimmedText() {
        assertEquals("The Last Train", CommandContext.requireText(" The Last Train ", "Title"));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1, 1999, 2000})
    void maxLengthAcceptsUpToTheLimit(int length) {
        String value = "x".repeat(length);
        assertSame(value, CommandContext.maxLength(value, 2000, "Description"));
    }

    @Test
    void maxLengthRejectsOneCharacterMoreAndIgnoresNull() {
        BadRequestException error = assertThrows(BadRequestException.class,
                () -> CommandContext.maxLength("x".repeat(2001), 2000, "Description"));
        assertEquals("Description must have at most 2000 characters", error.getMessage());
        assertNull(CommandContext.maxLength(null, 2000, "Description"));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(ints = {0, -1, Integer.MIN_VALUE})
    void requirePositiveRejectsMissingZeroAndNegative(Integer value) {
        BadRequestException error = assertThrows(BadRequestException.class,
                () -> CommandContext.requirePositive(value, "Duration"));
        assertEquals("Duration must be a positive number", error.getMessage());
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 86400, Integer.MAX_VALUE})
    void requirePositiveAcceptsPositiveNumbers(int value) {
        assertEquals(value, CommandContext.requirePositive(value, "Duration"));
    }

    @Test
    void withoutARequestedNumberTheNextOneAfterTheLargestIsUsed() {
        assertEquals(1, resolve(List.of(), null, null));
        // a gap (2, 3, 4) is not filled, and the order of the siblings does not matter
        assertEquals(6, resolve(List.of(scene(10, 5), scene(11, 1)), null, null));
    }

    @Test
    void aFreeRequestedNumberIsUsed() {
        assertEquals(3, resolve(List.of(scene(10, 1), scene(11, 5)), 3, null));
    }

    @Test
    void aNumberUsedByASiblingIsRejected() {
        List<Scene> siblings = List.of(scene(10, 1), scene(11, 2));
        BadRequestException error = assertThrows(BadRequestException.class, () -> resolve(siblings, 2, null));
        assertEquals("Scene number 2 already exists in this movie", error.getMessage());
        assertThrows(BadRequestException.class, () -> resolve(siblings, 2, 10L));
    }

    @Test
    void anEditedElementMayKeepItsOwnNumber() {
        assertEquals(2, resolve(List.of(scene(10, 1), scene(11, 2)), 2, 11L));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1})
    void aRequestedNumberMustBePositive(int requested) {
        BadRequestException error = assertThrows(BadRequestException.class, () -> resolve(List.of(), requested, null));
        assertEquals("Scene number must be a positive number", error.getMessage());
    }
}
