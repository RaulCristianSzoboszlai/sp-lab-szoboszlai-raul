package com.shotboard;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.test.context.ActiveProfiles;

import java.net.http.HttpResponse;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Integration tests of {@code /api/movies}: CRUD, validation (400) and unknown ids (404).
 */
@ActiveProfiles("test") // in-memory database, see application-test.properties
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class MoviesControllerIntegrationTests {

    @Autowired
    private Environment environment;

    private ApiClient api;

    @BeforeEach
    void setUp() {
        api = new ApiClient(environment);
    }

    @Test
    void fullCrudOnMovies() throws Exception {
        String newMovie = """
                {
                  "title": "  The Last Train  ",
                  "genre": "Drama",
                  "description": "A man misses the last train home.",
                  "director": "Szoboszlai Raul"
                }
                """;

        // CREATE
        HttpResponse<String> created = api.send("POST", "/api/movies", newMovie);
        assertEquals(201, created.statusCode(), created.body());
        assertTrue(created.body().contains("\"title\":\"The Last Train\""), created.body()); // trimmed
        assertTrue(created.body().contains("\"genre\":\"Drama\""), created.body());
        long movieId = ApiClient.idFromLocation(created);

        // READ ALL
        HttpResponse<String> all = api.send("GET", "/api/movies", null);
        assertEquals(200, all.statusCode());
        assertTrue(all.body().contains("The Last Train"), all.body());

        // READ ONE
        HttpResponse<String> one = api.send("GET", "/api/movies/" + movieId, null);
        assertEquals(200, one.statusCode(), one.body());
        assertTrue(one.body().contains("\"director\":\"Szoboszlai Raul\""), one.body());

        // UPDATE
        HttpResponse<String> updated = api.send("PUT", "/api/movies/" + movieId,
                "{\"title\":\"The Last Train (director's cut)\",\"genre\":\"Thriller\"}");
        assertEquals(200, updated.statusCode(), updated.body());
        HttpResponse<String> afterUpdate = api.send("GET", "/api/movies/" + movieId, null);
        assertTrue(afterUpdate.body().contains("director's cut"), afterUpdate.body());
        assertTrue(afterUpdate.body().contains("\"genre\":\"Thriller\""), afterUpdate.body());
        assertTrue(afterUpdate.body().contains("\"director\":null"), afterUpdate.body());

        // DELETE
        assertEquals(204, api.send("DELETE", "/api/movies/" + movieId, null).statusCode());
        assertEquals(404, api.send("GET", "/api/movies/" + movieId, null).statusCode());
        assertEquals(404, api.send("DELETE", "/api/movies/" + movieId, null).statusCode());
        assertEquals(404, api.send("PUT", "/api/movies/" + movieId, newMovie).statusCode());
    }

    @Test
    void movieWithoutTitleIsRejected() throws Exception {
        HttpResponse<String> blank = api.send("POST", "/api/movies", "{\"title\":\"   \",\"genre\":\"Drama\"}");
        assertEquals(400, blank.statusCode(), blank.body());
        assertTrue(blank.body().contains("\"error\":\"Title is required\""), blank.body());

        assertEquals(400, api.send("POST", "/api/movies", "{\"genre\":\"Drama\"}").statusCode());
    }

    @Test
    void tooLongDescriptionIsRejected() throws Exception {
        String body = "{\"title\":\"Long\",\"description\":\"" + "x".repeat(2001) + "\"}";
        assertEquals(400, api.send("POST", "/api/movies", body).statusCode());
    }

    @Test
    void unknownMovieReturns404WithErrorMessage() throws Exception {
        HttpResponse<String> missing = api.send("GET", "/api/movies/999999", null);
        assertEquals(404, missing.statusCode());
        assertTrue(missing.body().contains("Movie with id 999999 does not exist"), missing.body());
    }
}
