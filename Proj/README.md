# ShotBoard – Film Storyboard Planner

ShotBoard is a web application that replaces the paper or Excel storyboard. A director, student or content
creator organizes a film as a tree **Movie → Scene → Shot**, attaches a storyboard frame (an image) and the
details to every shot, and gets an automatic production summary: total runtime, shots per scene, the
longest scene, and shots grouped by location, camera angle and time of day.

```
Movie: "The Last Train"
├── Scene 1: Train station (Night)
│   ├── Shot 1.1: Wide shot of empty platform     (Wide, 8 s, Gara de Nord)
│   ├── Shot 1.2: Close-up on character's face    (Close-up, 4 s, "I'm too late...")
│   └── Shot 1.3: Train leaving, seen from behind (Wide, 6 s, Gara de Nord)
└── Scene 2: Inside the train (Night)
    └── ...
```

This is the individual project for the *Software Patterns* course. It reuses the design patterns from the
labs (see [Design patterns](#design-patterns)). The original idea is in [`PROJECT_IDEA.md`](PROJECT_IDEA.md).

## Tech stack

| Part | Technology |
|---|---|
| Backend | Java 21, Spring Boot 4.1 (REST API) |
| Persistence | Spring Data JPA + H2 file database |
| Frontend | HTML + CSS + vanilla JavaScript (ES modules, `fetch`, `EventSource`); no frameworks, no CDNs, works offline |
| Build | Maven (wrapper included) |
| Tests | JUnit 5, Spring Boot Test (in-memory H2) |

## Running

`Proj/` is a standalone Maven project. You only need JDK 21; the wrapper downloads Maven.

```bash
cd Proj
./mvnw spring-boot:run          # Windows: mvnw.cmd spring-boot:run
```

| URL | What |
|---|---|
| <http://localhost:8080> | the web interface |
| <http://localhost:8080/api/movies> | the REST API |
| <http://localhost:8080/h2-console> | the H2 console. JDBC URL `jdbc:h2:file:~/h2db/shotboarddb`, user `sa`, empty password |

On the first start the database is empty, so the example movie **"The Last Train"** is created
(3 scenes, 8 shots, 55 s). To turn this off, set `shotboard.seed-demo=false` in `application.properties`
or pass `--shotboard.seed-demo=false`. The demo is never created again once the database has a movie.

### Where the data is stored

| Data | Location | Reset |
|---|---|---|
| Movies, scenes, shots | `~/h2db/shotboarddb.mv.db` (H2 file database in your home folder) | stop the app and delete the file |
| Storyboard frames | `uploads/frames/shot-<id>.png\|jpg`, relative to the folder the app is started from (ignored by Git) | delete the folder |

The database stores only the frame's **filename**, never the image bytes.

### Tests

```bash
cd Proj
./mvnw test                          # all the tests
./mvnw test -Dgroups=regression      # only the non-regression tests
```

The tests use the `test` profile (`src/test/resources/application-test.properties`): an in-memory H2 database,
frames in a temporary folder and no demo movie, so they never touch your real data. Every integration test class
is annotated with `@ShotBoardIntegrationTest` (application on a random port + `test` profile), so the test
database is configured in one place.

| Kind | Where | Tag | What it checks |
|---|---|---|---|
| Integration | `src/test/java/com/shotboard/*IntegrationTests.java` | `integration` | each endpoint over HTTP, with the real application and database |
| Non-regression | `src/test/java/com/shotboard/regression/` | `regression` | the REST API behaves exactly as before a refactoring (see below) |
| Unit | `commands/`, `storage/`, `strategy/`, `visitor/` | | single classes, without Spring |

#### Non-regression tests

They protect the REST API contract while the persistence layer is replaced. They use **only HTTP**, never the
repositories, the database or the disk, so they stay valid whatever database the application uses.

* `RegressionFixture` builds "The Last Train" through the API (3 scenes, 8 shots, 55 s, scenes and shots created
  out of order, edits, a PNG frame) plus an empty movie.
* `GoldenMasterRegressionTests` compares every response (status, `Location`, `Content-Type`, body) with the
  **golden files** in `src/test/resources/regression/golden/`, recorded on the original H2 version.
  `JsonNormalizer` replaces the real ids with stable labels (`<movie:last-train>`, `<scene:2>`, `<shot:1.2>`),
  also inside `frameUrl`, `frameImage` and `Location`. Property order does not matter, array order does.
* `ApiContractRegressionTests` checks the status code and the exact error message of 51 invalid requests and
  7 invalid uploads (and that they change nothing), the response headers, automatic numbering and renumbering,
  cascade delete, and the frame upload / conditional GET (`304`) / PNG→JPG replacement / delete.

When an API change is **intended**, record the golden files again and review the diff before committing:

```bash
./mvnw test -Dgroups=regression -Dregression.record=true
git diff src/test/resources/regression/golden
```

## Using the web interface

* **Movies** (`#/movies`): cards with title, genre, director and scene count. Create, edit or delete movies.
* **Movie tree** (`#/movies/{id}`): expandable tree Movie → Scenes → Shots. Add, edit or delete scenes and shots.
  Click a shot to open its detail panel, which shows all its fields and the storyboard frame and lets you upload or
  replace the frame (PNG/JPG, at most 5 MB).
* **Summary** (`#/movies/{id}/summary`): stat tiles (runtime, scenes, shots, longest scene), shots per scene, and
  tables grouped by location, camera angle and time of day.
* **Live updates**: open the same movie in two tabs. A change made in one tab appears in the other right away
  (server-sent events on `/api/events`).

## REST API

All bodies are JSON unless noted. Errors are returned as `{"error": "message"}`.

| Method | Endpoint | Description | Success | Errors |
|---|---|---|---|---|
| GET | `/api/movies` | list movies | 200 | |
| POST | `/api/movies` | create a movie | 201 + `Location` | 400 |
| GET | `/api/movies/{id}` | get a movie | 200 | 404 |
| PUT | `/api/movies/{id}` | update a movie | 200 | 400, 404 |
| DELETE | `/api/movies/{id}` | delete a movie with its scenes, shots and frame files | 204 | 404 |
| GET | `/api/movies/{id}/tree` | full nested tree Movie → Scene → Shot | 200 | 404 |
| GET | `/api/movies/{id}/summary` | production summary | 200 | 404 |
| GET | `/api/movies/{movieId}/scenes` | scenes of a movie, ordered by number | 200 | 404 |
| POST | `/api/movies/{movieId}/scenes` | add a scene (without a number it gets the next free one) | 201 + `Location` | 400, 404 |
| GET | `/api/scenes/{id}` | get a scene | 200 | 404 |
| PUT | `/api/scenes/{id}` | update a scene | 200 | 400, 404 |
| DELETE | `/api/scenes/{id}` | delete a scene with its shots and frame files | 204 | 404 |
| GET | `/api/scenes/{sceneId}/shots` | shots of a scene, ordered by number | 200 | 404 |
| POST | `/api/scenes/{sceneId}/shots` | add a shot (without a number it gets the next free one) | 201 + `Location` | 400, 404 |
| GET | `/api/shots/{id}` | get a shot | 200 | 404 |
| PUT | `/api/shots/{id}` | update a shot | 200 | 400, 404 |
| DELETE | `/api/shots/{id}` | delete a shot and its frame file | 204 | 404 |
| POST | `/api/shots/{id}/frame` | upload or replace the frame (`multipart/form-data`, field `file`, PNG/JPG ≤ 5 MB) | 200 (the shot) | 400, 404, 413 |
| GET | `/api/shots/{id}/frame` | the frame image, with `Content-Type` and `Last-Modified` | 200, 304 on `If-Modified-Since` | 404 |
| DELETE | `/api/shots/{id}/frame` | remove the frame and keep the shot | 204 | 404 |
| GET | `/api/events` | server-sent events stream of changes `{movieId, entityType, action, entityId}` | 200 (`text/event-stream`) | |

### Fields

| Entity | Fields (JSON) |
|---|---|
| Movie | `id`, `title` (required), `genre`, `director`, `description` (≤ 2000), `sceneCount` (read-only) |
| Scene | `id`, `number`, `title` (required), `description`, `timeOfDay` (`DAY` / `NIGHT`), `movieId`, `shotCount` (read-only) |
| Shot | `id`, `number`, `description` (required), `dialogue` (≤ 4000), `cameraAngle`, `durationSeconds` (1–86400, required), `location`, read-only: `sceneId`, `code` (e.g. `"1.2"`), `frameImage`, `hasFrame`, `frameUrl` |

Camera angles: `WIDE`, `MEDIUM`, `CLOSE_UP`, `EXTREME_CLOSE_UP`, `OVER_THE_SHOULDER`, `POINT_OF_VIEW`,
`LOW_ANGLE`, `HIGH_ANGLE`, `AERIAL`.

### Examples

```bash
# create a movie, a scene and a shot
curl -i -X POST localhost:8080/api/movies -H "Content-Type: application/json" \
     -d '{"title":"The Last Train","genre":"Drama"}'
curl -i -X POST localhost:8080/api/movies/1/scenes -H "Content-Type: application/json" \
     -d '{"title":"Train station","timeOfDay":"NIGHT"}'
curl -i -X POST localhost:8080/api/scenes/1/shots -H "Content-Type: application/json" \
     -d '{"description":"Wide shot of empty platform","cameraAngle":"WIDE","durationSeconds":8,"location":"Gara de Nord"}'

# upload a storyboard frame and look at the result
curl -i -X POST localhost:8080/api/shots/1/frame -F "file=@frame.png;type=image/png"
curl localhost:8080/api/movies/1/tree
curl localhost:8080/api/movies/1/summary
```

## Project structure

```
Proj/
├── pom.xml, mvnw, mvnw.cmd, .mvn/      standalone Maven project
├── PROJECT_IDEA.md                     the original project idea
└── src/
    ├── main/java/com/shotboard/
    │   ├── ShotBoardApplication.java   entry point + CORS configuration
    │   ├── DemoDataSeeder.java         creates "The Last Train" in an empty database
    │   ├── models/        Movie, Scene, Shot (JPA entities, Composite), StoryElement, CameraAngle, TimeOfDay
    │   ├── persistence/   CrudRepository / ChildCrudRepository (Adapter targets), Spring Data repositories and adapters
    │   ├── commands/      Command, CommandContext and one command per operation
    │   ├── controllers/   REST controllers, SSE endpoint, exceptions and ApiExceptionHandler
    │   ├── visitor/       StoryVisitor, TreeBuilderVisitor, SummaryVisitor
    │   ├── strategy/      ShotGroupingStrategy and the location / camera angle / time of day groupings
    │   ├── storage/       FrameStorage, FrameImage, RealFrameImage, FrameImageProxy
    │   ├── observer/      Subject, Observer, StoryboardChangeSubject, SseObserver, StoryboardChange
    │   └── dto/           TreeNode, MovieSummary, SceneSummary, GroupSummary
    ├── main/resources/
    │   ├── application.properties
    │   └── static/        index.html, css/style.css, js/api.js, js/app.js
    ├── test/java/         integration tests (HTTP on a random port), regression/ (non-regression tests), unit tests
    └── test/resources/    application-test.properties, regression/golden/ (recorded API responses)
```

## Design patterns

| Pattern | Where | Participants |
|---|---|---|
| **Composite** | `models/` | `StoryElement` (component), `Movie` and `Scene` (composites), `Shot` (leaf) |
| **Visitor** | `visitor/` | `StoryVisitor` (visitor), `TreeBuilderVisitor` and `SummaryVisitor` (concrete visitors), `Movie` / `Scene` / `Shot` (elements, `accept`) |
| **Strategy** | `strategy/` | `ShotGroupingStrategy` (strategy), `GroupByLocationStrategy`, `GroupByCameraAngleStrategy`, `GroupByTimeOfDayStrategy` (concrete strategies), `SummaryVisitor` (context). A new grouping is one new `@Component` class |
| **Proxy** | `storage/` | `FrameImage` (subject), `RealFrameImage` (real subject, reads the bytes), `FrameImageProxy` (virtual proxy: answers the metadata from the file system and loads the bytes only when needed, so a `304 Not Modified` never reads the file) |
| **Adapter** | `persistence/` | `CrudRepository` / `ChildCrudRepository` (targets), `MoviesRepositoryAdapter`, `ScenesRepositoryAdapter`, `ShotsRepositoryAdapter` (adapters), Spring Data JPA repositories (adaptees) |
| **Command** | `commands/` | `Command<T>` (command), `CreateMovieCommand`, `UploadFrameCommand`, ... (concrete commands), `CommandContext` (receiver side), REST controllers (client / invoker) |
| **Observer** | `observer/` | `Subject` / `Observer`, `StoryboardChangeSubject` (concrete subject), `SseObserver` (concrete observer, one per browser), `GET /api/events` |
| **Dependency Injection / Singleton** | everywhere | Spring singleton beans injected through constructors (repositories, `FrameStorage`, `CommandContext`, the list of strategies, the subject) |

Every pattern class names its pattern and participant in its Javadoc.

## Development history

Each feature was developed on its own branch and merged into `main` through a pull request.

| PR | Branch | Content |
|---|---|---|
| #9 | `proj-idea` | project idea |
| #10 | `proj-setup` | Spring Boot skeleton and H2 configuration |
| #11 | `proj-movies` | movies: entity, repository, commands and REST controller |
| #12 | `proj-scenes` | scenes and the Movie → Scene relationship |
| #13 | `proj-shots` | shots, the Scene → Shot relationship and the storyboard frame upload |
| #14 | `proj-tree-view` | tree endpoint (Composite + Visitor) |
| #15 | `proj-summary` | summary endpoint (Visitor + Strategy) |
| #16 | `proj-ui` | web interface with live updates (Observer) |
| #17 | `proj-final` | demo data, more tests, README and polish |
| #18 | `proj-regression-tests` | non-regression tests: golden master of the REST API, before moving the database |
