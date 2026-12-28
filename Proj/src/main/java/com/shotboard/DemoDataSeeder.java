package com.shotboard;

import com.shotboard.models.CameraAngle;
import com.shotboard.models.Movie;
import com.shotboard.models.Scene;
import com.shotboard.models.Shot;
import com.shotboard.models.TimeOfDay;
import com.shotboard.persistence.CrudRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.stereotype.Component;

/**
 * Fills an empty database with the example movie of the project idea ("The Last Train"),
 * so the application has something to show on its first start.
 * <p>
 * Enabled by {@code shotboard.seed-demo=true} (the default); the tests turn it off.
 * Nothing happens when the database already contains at least one movie, so restarting the
 * application never duplicates the demo and never touches the user's own data.
 * <p>
 * The whole tree is built in memory and saved with one call: the movies adapter saves the new scenes and
 * shots together with the movie (what the {@code cascade = ALL} of JPA used to do).
 */
@Component
@ConditionalOnBooleanProperty(name = "shotboard.seed-demo", matchIfMissing = true)
public class DemoDataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);

    private final CrudRepository<Movie, Long> moviesRepository;

    public DemoDataSeeder(CrudRepository<Movie, Long> moviesRepository) {
        this.moviesRepository = moviesRepository;
    }

    @Override
    public void run(String... args) {
        if (!moviesRepository.findAll().isEmpty()) {
            return;
        }
        Movie movie = moviesRepository.save(buildDemoMovie());
        log.info("Demo movie \"{}\" created (id {}). Set shotboard.seed-demo=false to disable it.",
                movie.getTitle(), movie.getId());
    }

    /**
     * "The Last Train": 3 scenes, 8 shots, 55 seconds, no storyboard frames.
     */
    static Movie buildDemoMovie() {
        Movie movie = new Movie("The Last Train");
        movie.setGenre("Drama");
        movie.setDirector("Ana Popescu");
        movie.setDescription("A man runs to catch the last night train out of Bucharest "
                + "and has to decide what he leaves behind.");

        Scene station = scene(movie, 1, "Train station", TimeOfDay.NIGHT,
                "The main character arrives on an empty platform just as the last train departs.");
        shot(station, 1, "Wide shot of empty platform", CameraAngle.WIDE, 8, "Gara de Nord", null);
        shot(station, 2, "Close-up on character's face", CameraAngle.CLOSE_UP, 4, "Gara de Nord",
                "I'm too late...");
        shot(station, 3, "Train leaving, seen from behind", CameraAngle.WIDE, 6, "Gara de Nord", null);

        Scene train = scene(movie, 2, "Inside the train", TimeOfDay.NIGHT,
                "He jumped on the last wagon after all; a quiet ride through the city lights.");
        shot(train, 1, "Passenger looking out of the window", CameraAngle.MEDIUM, 10, "Train wagon", null);
        shot(train, 2, "Ticket inspector asks for the ticket", CameraAngle.OVER_THE_SHOULDER, 7, "Train wagon",
                "Ticket, please.");
        shot(train, 3, "City lights passing by the window", CameraAngle.POINT_OF_VIEW, 5, "Train wagon", null);

        Scene arrival = scene(movie, 3, "Arrival at dawn", TimeOfDay.DAY,
                "The train reaches the mountains in the morning.");
        shot(arrival, 1, "Train crossing a bridge over the valley", CameraAngle.AERIAL, 9, "Prahova Valley", null);
        shot(arrival, 2, "Character steps off the train", CameraAngle.LOW_ANGLE, 6, "Sinaia station",
                "So this is where it ends.");
        return movie;
    }

    private static Scene scene(Movie movie, int number, String title, TimeOfDay timeOfDay, String description) {
        Scene scene = new Scene(number, title);
        scene.setTimeOfDay(timeOfDay);
        scene.setDescription(description);
        movie.addScene(scene);
        return scene;
    }

    private static void shot(Scene scene, int number, String description, CameraAngle angle, int seconds,
                             String location, String dialogue) {
        Shot shot = new Shot(number, description, angle, seconds, location);
        shot.setDialogue(dialogue);
        scene.addShot(shot);
    }
}
