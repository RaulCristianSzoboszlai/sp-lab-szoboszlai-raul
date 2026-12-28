package com.shotboard.e2e;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.FilePayload;
import com.shotboard.ApiClient;
import com.shotboard.MongoTestSupport;
import com.shotboard.TestImages;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.AfterTestExecutionCallback;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;

import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * End-to-end tests of the web interface (REQ-20 of {@code docs/VALIDATION_PLAN.md}): Playwright drives a real
 * Chromium browser, without a window, that clicks and types like a user in the real application.
 * <p>
 * Not part of {@code ./mvnw verify} (tag {@code e2e}), because they need a browser: run them with
 * {@code ./mvnw verify -Pe2e}, which also downloads it. The configuration is the one of
 * {@link com.shotboard.ShotBoardIntegrationTest}, written here without its tag {@code integration}, which would
 * make them run every time. When a test fails, {@code target/e2e-screenshots} shows what the browser displayed.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@ContextConfiguration(initializers = MongoTestSupport.class)
@Tag("e2e")
@DisplayName("End-to-end: the web interface in a browser")
class WebInterfaceE2eTests {

    private static final Path SCREENSHOTS = Path.of("target", "e2e-screenshots");

    private static Playwright playwright;
    private static Browser browser;

    @Autowired
    private Environment environment;

    private ApiClient api;
    private BrowserContext context;
    private Page page;
    private final List<String> scriptErrors = new CopyOnWriteArrayList<>();

    /** Runs before {@link #closeTheBrowserWindow()}, while the pages are still open. */
    @RegisterExtension
    final AfterTestExecutionCallback screenshotOnFailure = test -> {
        if (test.getExecutionException().isPresent()) {
            for (int i = 0; i < context.pages().size(); i++) {
                context.pages().get(i).screenshot(new Page.ScreenshotOptions().setFullPage(true)
                        .setPath(SCREENSHOTS.resolve(test.getRequiredTestMethod().getName() + "-tab" + (i + 1) + ".png")));
            }
        }
    };

    @BeforeAll
    static void startTheBrowser() {
        // the browser is installed by the Maven profile "e2e"; without this Playwright would download all of them
        playwright = Playwright.create(new Playwright.CreateOptions()
                .setEnv(Map.of("PLAYWRIGHT_SKIP_BROWSER_DOWNLOAD", "1")));
        browser = playwright.chromium().launch();
    }

    @AfterAll
    static void stopTheBrowser() {
        if (playwright != null) {
            playwright.close(); // closes the browser as well
        }
    }

    @BeforeEach
    void openABrowserWindow() {
        api = new ApiClient(environment);
        context = browser.newContext(new Browser.NewContextOptions().setBaseURL(api.baseUrl())
                .setViewportSize(1280, 900));
        page = openTab();
    }

    @AfterEach
    void closeTheBrowserWindow() {
        context.close();
        assertEquals(List.of(), scriptErrors, "JavaScript errors in the page");
    }

    private Page openTab() {
        Page tab = context.newPage();
        tab.onPageError(scriptErrors::add);
        return tab;
    }

    // ------------------------------------------------------------------ helpers

    private long post(String path, String body) throws Exception {
        HttpResponse<String> created = api.send("POST", path, body);
        assertEquals(201, created.statusCode(), created.body());
        return ApiClient.idFromLocation(created);
    }

    private static Locator button(Locator parent, String name) {
        return parent.getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName(name).setExact(true));
    }

    private static Locator main(Page tab) {
        return tab.getByRole(AriaRole.MAIN);
    }

    private static Locator dialog(Page tab) {
        return tab.getByRole(AriaRole.DIALOG); // only the open one is visible to the user
    }

    private static Locator storyboard(Page tab) {
        return tab.locator("section.tree");
    }

    private static Locator tile(Page tab, String label) {
        // the exact label: "Scenes" is not "Longest scene"
        Locator exactLabel = tab.getByText(label, new Page.GetByTextOptions().setExact(true));
        return tab.locator(".tile").filter(new Locator.FilterOptions().setHas(exactLabel)).locator(".tile-value");
    }

    private static FilePayload image(String name) throws Exception {
        return new FilePayload(name, "image/png", TestImages.png());
    }

    // ------------------------------------------------------------------ scenarios

    @Test
    @DisplayName("REQ-20: a user plans a movie in the browser: movie, scene, shot, image, tree and summary")
    void planAMovieFromStartToEnd() throws Exception {
        // create a movie
        page.navigate("/");
        button(main(page), "+ New movie").click();
        dialog(page).getByLabel("Title").fill("The Last Train");
        dialog(page).getByLabel("Genre").fill("Drama");
        dialog(page).getByLabel("Director").fill("Ana Popescu");
        button(dialog(page), "Create movie").click();
        assertThat(page.getByRole(AriaRole.HEADING, new Page.GetByRoleOptions().setLevel(1))).hasText("The Last Train");
        assertThat(main(page)).containsText("Drama · Directed by Ana Popescu");

        // add a scene
        button(main(page), "+ Add scene").click();
        dialog(page).getByLabel("Title").fill("Train station");
        dialog(page).getByLabel("Time of day").selectOption("NIGHT");
        button(dialog(page), "Add scene").click();
        assertThat(storyboard(page)).containsText("Scene 1: Train station (Night)");

        // add a shot
        button(main(page), "+ Add shot").click();
        dialog(page).getByLabel("Description").fill("Wide shot of empty platform");
        dialog(page).getByLabel("Camera angle").selectOption("WIDE");
        dialog(page).getByLabel("Duration (seconds)").fill("75");
        dialog(page).getByLabel("Location").fill("Gara de Nord");
        button(dialog(page), "Add shot").click();

        // the tree shows it, and its details are open
        Locator shotRow = storyboard(page).locator(".shot-row");
        assertThat(shotRow).hasCount(1);
        assertThat(shotRow).containsText("1.1");
        assertThat(shotRow).containsText("Wide shot of empty platform");
        Locator details = page.locator(".shot-panel");
        assertThat(details).containsText("1m 15s (75 s)");
        assertThat(details).containsText("Gara de Nord");
        assertThat(details).containsText("No storyboard frame yet");

        // upload its image: the browser really displays it (16 x 9 pixels)
        details.getByLabel("Choose a storyboard frame image").setInputFiles(image("platform.png"));
        Locator frame = details.getByAltText("Storyboard frame of shot 1.1");
        assertThat(frame).hasJSProperty("naturalWidth", 16);
        assertThat(shotRow).containsText("Frame");

        // the tree is expandable: a closed scene hides its shots
        storyboard(page).locator("summary").click();
        assertThat(shotRow).isHidden();
        storyboard(page).locator("summary").click();
        assertThat(shotRow).isVisible();

        // the summary
        main(page).getByRole(AriaRole.LINK, new Locator.GetByRoleOptions().setName("Summary").setExact(true)).click();
        assertThat(tile(page, "Total runtime")).hasText("00:01:15");
        assertThat(tile(page, "Scenes")).hasText("1");
        assertThat(tile(page, "Shots")).hasText("1");
        assertThat(tile(page, "Longest scene")).hasText("Scene 1");
        Locator byLocation = page.locator("section.panel")
                .filter(new Locator.FilterOptions().setHasText("Shots by location"));
        assertThat(byLocation).containsText("Gara de Nord");
    }

    @Test
    @DisplayName("REQ-20: a shot is deleted only after the user confirms")
    void deleteAShot() throws Exception {
        long movieId = post("/api/movies", "{\"title\":\"Delete a shot\"}");
        long sceneId = post("/api/movies/" + movieId + "/scenes", "{\"title\":\"Scene\"}");
        long shotId = post("/api/scenes/" + sceneId + "/shots", "{\"description\":\"Unwanted\",\"durationSeconds\":5}");
        post("/api/scenes/" + sceneId + "/shots", "{\"description\":\"Kept\",\"durationSeconds\":5}");
        page.navigate("/#/movies/" + movieId);
        Locator shotRows = storyboard(page).locator(".shot-row");
        shotRows.filter(new Locator.FilterOptions().setHasText("Unwanted")).click();

        // the user changes their mind
        button(main(page), "Delete shot").click();
        assertThat(dialog(page)).containsText("Delete shot 1.1?");
        button(dialog(page), "Cancel").click();
        assertThat(dialog(page)).isHidden();
        assertThat(shotRows).hasCount(2);

        // the user confirms
        button(main(page), "Delete shot").click();
        button(dialog(page), "Delete").click();
        assertThat(shotRows).hasCount(1);
        assertThat(shotRows).containsText("Kept");
        assertEquals(404, api.send("GET", "/api/shots/" + shotId, null).statusCode());
    }

    @Test
    @DisplayName("REQ-18: a change made in one tab appears in the other tab, without a reload")
    void aChangeInOneTabAppearsInTheOther() throws Exception {
        long movieId = post("/api/movies", "{\"title\":\"Two tabs\"}");
        post("/api/movies/" + movieId + "/scenes", "{\"title\":\"Shared scene\"}");
        Page otherTab = openTab();
        for (Page tab : List.of(page, otherTab)) {
            tab.navigate("/#/movies/" + movieId);
            assertThat(tab.locator("#live-status")).hasText("Live");
            assertThat(storyboard(tab)).containsText("No shots yet.");
        }
        otherTab.evaluate("window.notReloaded = true");

        button(main(page), "+ Add shot").click();
        dialog(page).getByLabel("Description").fill("Added in the first tab");
        dialog(page).getByLabel("Duration (seconds)").fill("5");
        button(dialog(page), "Add shot").click();

        assertThat(storyboard(otherTab)).containsText("Added in the first tab");
        assertEquals(true, otherTab.evaluate("window.notReloaded === true"));
    }

    @Test
    @DisplayName("REQ-19: the form shows what is wrong and keeps the data, so the user can correct it")
    void aWrongFormCanBeCorrected() throws Exception {
        long movieId = post("/api/movies", "{\"title\":\"Wrong form\"}");
        post("/api/movies/" + movieId + "/scenes", "{\"title\":\"First\"}");
        page.navigate("/#/movies/" + movieId);

        button(main(page), "+ Add scene").click();
        dialog(page).getByLabel("Title").fill("Second");
        dialog(page).getByLabel("Scene number").fill("1");
        button(dialog(page), "Add scene").click();
        assertThat(dialog(page).getByRole(AriaRole.ALERT)).hasText("Scene number 1 already exists in this movie");
        assertThat(dialog(page).getByLabel("Title")).hasValue("Second");

        dialog(page).getByLabel("Scene number").fill("2");
        button(dialog(page), "Add scene").click();
        assertThat(dialog(page)).isHidden();
        assertThat(storyboard(page)).containsText("Scene 2: Second");
    }
}
