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
 * Integration tests of the scene endpoints: CRUD, automatic numbering, validation and cascade delete.
 */
@ActiveProfiles("test") // in-memory database, see application-test.properties
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ScenesControllerIntegrationTests {

    @Autowired
    private Environment environment;

    private ApiClient api;

    @BeforeEach
    void setUp() {
        api = new ApiClient(environment);
    }

    private long createMovie(String title) throws Exception {
        HttpResponse<String> created = api.send("POST", "/api/movies", "{\"title\":\"" + title + "\"}");
        assertEquals(201, created.statusCode(), created.body());
        return ApiClient.idFromLocation(created);
    }

    private HttpResponse<String> createScene(long movieId, String body) throws Exception {
        return api.send("POST", "/api/movies/" + movieId + "/scenes", body);
    }

    @Test
    void fullCrudOnScenes() throws Exception {
        long movieId = createMovie("The Last Train");

        // CREATE (number assigned automatically)
        HttpResponse<String> created = createScene(movieId, """
                { "title": "Train station", "description": "Empty platform", "timeOfDay": "NIGHT" }
                """);
        assertEquals(201, created.statusCode(), created.body());
        assertTrue(created.body().contains("\"number\":1"), created.body());
        assertTrue(created.body().contains("\"timeOfDay\":\"NIGHT\""), created.body());
        assertTrue(created.body().contains("\"movieId\":" + movieId), created.body());
        assertFalse(created.body().contains("\"movie\":"), created.body()); // no back-reference recursion
        long sceneId = ApiClient.idFromLocation(created);

        // READ ONE
        HttpResponse<String> one = api.send("GET", "/api/scenes/" + sceneId, null);
        assertEquals(200, one.statusCode(), one.body());
        assertTrue(one.body().contains("\"title\":\"Train station\""), one.body());

        // the movie now reports one scene
        HttpResponse<String> movie = api.send("GET", "/api/movies/" + movieId, null);
        assertTrue(movie.body().contains("\"sceneCount\":1"), movie.body());
        assertFalse(movie.body().contains("\"scenes\""), movie.body());

        // UPDATE (number kept when not sent)
        HttpResponse<String> updated = api.send("PUT", "/api/scenes/" + sceneId,
                "{\"title\":\"Inside the train\",\"timeOfDay\":\"DAY\"}");
        assertEquals(200, updated.statusCode(), updated.body());
        assertTrue(updated.body().contains("\"title\":\"Inside the train\""), updated.body());
        assertTrue(updated.body().contains("\"timeOfDay\":\"DAY\""), updated.body());
        assertTrue(updated.body().contains("\"number\":1"), updated.body());

        // DELETE
        assertEquals(204, api.send("DELETE", "/api/scenes/" + sceneId, null).statusCode());
        assertEquals(404, api.send("GET", "/api/scenes/" + sceneId, null).statusCode());
        assertEquals(404, api.send("DELETE", "/api/scenes/" + sceneId, null).statusCode());
        HttpResponse<String> movieAfterDelete = api.send("GET", "/api/movies/" + movieId, null);
        assertTrue(movieAfterDelete.body().contains("\"sceneCount\":0"), movieAfterDelete.body());
    }

    @Test
    void scenesAreNumberedAndListedInOrder() throws Exception {
        long movieId = createMovie("Numbering");

        assertTrue(createScene(movieId, "{\"title\":\"First\"}").body().contains("\"number\":1"));
        assertTrue(createScene(movieId, "{\"title\":\"Fifth\",\"number\":5}").body().contains("\"number\":5"));
        assertTrue(createScene(movieId, "{\"title\":\"Third\",\"number\":3}").body().contains("\"number\":3"));
        assertTrue(createScene(movieId, "{\"title\":\"Sixth\"}").body().contains("\"number\":6")); // last + 1

        HttpResponse<String> list = api.send("GET", "/api/movies/" + movieId + "/scenes", null);
        assertEquals(200, list.statusCode(), list.body());
        String body = list.body();
        assertTrue(body.indexOf("First") < body.indexOf("Third"), body);
        assertTrue(body.indexOf("Third") < body.indexOf("Fifth"), body);
        assertTrue(body.indexOf("Fifth") < body.indexOf("Sixth"), body);
    }

    @Test
    void duplicateOrInvalidSceneNumberIsRejected() throws Exception {
        long movieId = createMovie("Duplicates");
        createScene(movieId, "{\"title\":\"One\"}");
        long secondId = ApiClient.idFromLocation(createScene(movieId, "{\"title\":\"Two\"}"));

        HttpResponse<String> duplicate = createScene(movieId, "{\"title\":\"Again\",\"number\":1}");
        assertEquals(400, duplicate.statusCode(), duplicate.body());
        assertTrue(duplicate.body().contains("already exists"), duplicate.body());

        assertEquals(400, createScene(movieId, "{\"title\":\"Zero\",\"number\":0}").statusCode());
        assertEquals(400, api.send("PUT", "/api/scenes/" + secondId, "{\"title\":\"Two\",\"number\":1}").statusCode());
        // keeping its own number is allowed
        assertEquals(200, api.send("PUT", "/api/scenes/" + secondId, "{\"title\":\"Two\",\"number\":2}").statusCode());

        // the same number is fine in another movie
        long otherMovieId = createMovie("Other");
        assertEquals(201, createScene(otherMovieId, "{\"title\":\"One\",\"number\":1}").statusCode());
    }

    @Test
    void invalidSceneDataIsRejected() throws Exception {
        long movieId = createMovie("Validation");
        assertEquals(400, createScene(movieId, "{\"title\":\"  \"}").statusCode());
        assertEquals(400, createScene(movieId, "{\"title\":\"Dusk\",\"timeOfDay\":\"DUSK\"}").statusCode());
    }

    @Test
    void unknownMovieReturns404() throws Exception {
        assertEquals(404, api.send("GET", "/api/movies/999999/scenes", null).statusCode());
        assertEquals(404, createScene(999999, "{\"title\":\"Orphan\"}").statusCode());
        assertEquals(404, api.send("PUT", "/api/scenes/999999", "{\"title\":\"x\"}").statusCode());
    }

    @Test
    void deletingAMovieDeletesItsScenes() throws Exception {
        long movieId = createMovie("To be deleted");
        long sceneId = ApiClient.idFromLocation(createScene(movieId, "{\"title\":\"Doomed\"}"));

        assertEquals(204, api.send("DELETE", "/api/movies/" + movieId, null).statusCode());
        assertEquals(404, api.send("GET", "/api/scenes/" + sceneId, null).statusCode());
    }
}
