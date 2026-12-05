package com.shotboard.commands;

import com.shotboard.controllers.BadRequestException;
import com.shotboard.controllers.NotFoundException;
import com.shotboard.models.Movie;
import com.shotboard.models.Scene;
import com.shotboard.models.Shot;
import com.shotboard.persistence.ChildCrudRepository;
import com.shotboard.persistence.CrudRepository;
import com.shotboard.storage.FrameStorage;
import com.shotboard.strategy.ShotGroupingStrategy;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Objects;
import java.util.function.Function;

/**
 * Command pattern - Receiver side: shared context of the commands; stores the repositories
 * used to access the data layer, the frame storage and the shot grouping strategies,
 * plus small helpers used by several commands.
 * <p>
 * Singleton Spring bean: its collaborators are injected through the constructor (Dependency Injection)
 * and the context itself is injected into the controllers that build the commands.
 */
@Component
public class CommandContext {

    private final CrudRepository<Movie, Long> moviesRepository;
    private final ChildCrudRepository<Scene, Long> scenesRepository;
    private final ChildCrudRepository<Shot, Long> shotsRepository;
    private final FrameStorage frameStorage;
    private final List<ShotGroupingStrategy> groupingStrategies;

    /**
     * @param groupingStrategies every {@link ShotGroupingStrategy} bean, in {@code @Order} order (Strategy pattern)
     */
    public CommandContext(CrudRepository<Movie, Long> moviesRepository,
                          ChildCrudRepository<Scene, Long> scenesRepository,
                          ChildCrudRepository<Shot, Long> shotsRepository,
                          FrameStorage frameStorage,
                          List<ShotGroupingStrategy> groupingStrategies) {
        this.moviesRepository = moviesRepository;
        this.scenesRepository = scenesRepository;
        this.shotsRepository = shotsRepository;
        this.frameStorage = frameStorage;
        this.groupingStrategies = List.copyOf(groupingStrategies);
    }

    public CrudRepository<Movie, Long> getMoviesRepository() {
        return moviesRepository;
    }

    public ChildCrudRepository<Scene, Long> getScenesRepository() {
        return scenesRepository;
    }

    public ChildCrudRepository<Shot, Long> getShotsRepository() {
        return shotsRepository;
    }

    public FrameStorage getFrameStorage() {
        return frameStorage;
    }

    public List<ShotGroupingStrategy> getGroupingStrategies() {
        return groupingStrategies;
    }

    Movie requireMovie(Long id) {
        return moviesRepository.findById(id).orElseThrow(() -> NotFoundException.of("Movie", id));
    }

    Scene requireScene(Long id) {
        return scenesRepository.findById(id).orElseThrow(() -> NotFoundException.of("Scene", id));
    }

    Shot requireShot(Long id) {
        return shotsRepository.findById(id).orElseThrow(() -> NotFoundException.of("Shot", id));
    }

    /**
     * Trims the value; blank values become null.
     */
    static String clean(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    static String requireText(String value, String field) {
        String cleaned = clean(value);
        if (cleaned == null) {
            throw new BadRequestException(field + " is required");
        }
        return cleaned;
    }

    static String maxLength(String value, int max, String field) {
        if (value != null && value.length() > max) {
            throw new BadRequestException(field + " must have at most " + max + " characters");
        }
        return value;
    }

    static int requirePositive(Integer value, String field) {
        if (value == null || value <= 0) {
            throw new BadRequestException(field + " must be a positive number");
        }
        return value;
    }

    /**
     * Number of a new / edited element among its siblings (scenes of a movie, shots of a scene):
     * the requested number, or the next free one (last + 1) when none was given.
     * A number already used by another sibling is rejected.
     *
     * @param selfId id of the element being edited (it may keep its own number); null when creating
     */
    static <T> int resolveNumber(List<T> siblings, Function<T, Integer> numberOf, Function<T, Long> idOf,
                                 Integer requested, Long selfId, String label, String parentLabel) {
        if (requested == null) {
            return siblings.stream().mapToInt(numberOf::apply).max().orElse(0) + 1;
        }
        int number = requirePositive(requested, label + " number");
        boolean taken = siblings.stream()
                .anyMatch(s -> numberOf.apply(s) == number && !Objects.equals(idOf.apply(s), selfId));
        if (taken) {
            throw new BadRequestException(label + " number " + number + " already exists in this " + parentLabel);
        }
        return number;
    }
}
