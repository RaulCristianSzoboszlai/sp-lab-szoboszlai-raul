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
labs (see [Design patterns](#design-patterns)). The original idea is in [`PROJECT_IDEA.md`](PROJECT_IDEA.md);
it is kept as written at the start, so it still mentions the first version of the storage (H2 and image files on disk).

## Tech stack

| Part | Technology |
|---|---|
| Backend | Java 21, Spring Boot 4.1 (REST API) |
| Persistence | MongoDB through Spring Data MongoDB, images in GridFS; the database runs on another machine, in the cloud (MongoDB Atlas), or on a VM, in Docker or on this computer |
| Frontend | HTML + CSS + vanilla JavaScript (ES modules, `fetch`, `EventSource`); no frameworks, no CDNs, works offline |
| Build | Maven (wrapper included) |
| Tests | JUnit 5, Mockito, Spring Boot Test, Testcontainers (a throwaway MongoDB in Docker), Playwright (the web interface in a real browser), JaCoCo (code coverage) |

## Running

`Proj/` is a standalone Maven project. You need JDK 21 (the wrapper downloads Maven) and a MongoDB server.

The connection string is read, in this order, from:

1. the `MONGODB_URI` environment variable;
2. the line `MONGODB_URI=...` in `Proj/shotboard-secrets.properties` (copy
   [`shotboard-secrets.properties.example`](shotboard-secrets.properties.example); the real file is ignored by Git
   because it contains the password, and it is read from the folder the application is started from, so start it
   from `Proj/`);
3. otherwise a MongoDB on this computer, `mongodb://localhost:27017/shotboard`.

Pick one:

| MongoDB | How | `MONGODB_URI` |
|---|---|---|
| installed on this computer | [MongoDB Community Server](https://www.mongodb.com/try/download/community), running as a service | not needed |
| in Docker, here or on another machine (VM, server) | `MONGO_PASSWORD=<password> docker compose up -d` (see `docker-compose.yml`) | `mongodb://shotboard:<password>@<host>:27017/shotboard?authSource=admin` |
| in the cloud | a MongoDB Atlas cluster (see [below](#database-on-another-machine-mongodb-atlas)) | `mongodb+srv://<user>:<password>@<cluster>.mongodb.net/shotboard` |

```bash
cd Proj
./mvnw spring-boot:run          # Windows: mvnw.cmd spring-boot:run

# against another machine: put the connection string in shotboard-secrets.properties, or
MONGODB_URI="mongodb+srv://..." ./mvnw spring-boot:run        # PowerShell: $env:MONGODB_URI="mongodb+srv://..."
```

Never commit a connection string that contains a password.

On startup the log says which database is used, with the password masked:

```
Connecting to MongoDB at cluster0.xxxxx.mongodb.net (remote, MongoDB Atlas): mongodb+srv://shotboard-app:****@cluster0.xxxxx.mongodb.net/shotboard?...
Connected to MongoDB at cluster0.xxxxx.mongodb.net (remote, MongoDB Atlas), database shotboard, ping 38 ms
```

| URL | What |
|---|---|
| <http://localhost:8080> | the web interface |
| <http://localhost:8080/api/movies> | the REST API |
| <http://localhost:8080/actuator/health> | `UP` when the application runs and MongoDB answers; the `mongo` component is shown on its own (the only Actuator endpoint exposed) |

On the first start the database is empty, so the example movie **"The Last Train"** is created
(3 scenes, 8 shots, 55 s). To turn this off, set `shotboard.seed-demo=false` in `application.properties`
or pass `--shotboard.seed-demo=false`. The demo is never created again once the database has a movie.

### Database on another machine (MongoDB Atlas)

The application and the database run on different machines: the application on this computer, the database in
the cloud, on a free MongoDB Atlas cluster.

1. Create an account on <https://www.mongodb.com/cloud/atlas/register> and a **free M0 cluster** (e.g. AWS,
   Frankfurt `eu-central-1`).
2. **Database Access** → *Add New Database User*: user `shotboard-app`, a password, role *Read and write to any
   database* (or only the databases `shotboard` and `shotboard_test`).
3. **Network Access** → *Add IP Address*: *Add current IP address* (`0.0.0.0/0`, anyone, only for a demo).
4. **Connect** → *Drivers*: copy the connection string, put the password in it and the database name `shotboard`
   after the host:
   `mongodb+srv://shotboard-app:<password>@cluster0.xxxxx.mongodb.net/shotboard?retryWrites=true&w=majority`.
5. Put it in `Proj/shotboard-secrets.properties` as `MONGODB_URI=...` (or in the `MONGODB_URI` environment variable)
   and start the application. The log must say `remote, MongoDB Atlas` and <http://localhost:8080/actuator/health>
   must show `"mongo":{"status":"UP"}`.

A VM or a server instead of Atlas: run `docker-compose.yml` there (`MONGO_PASSWORD=<password> docker compose up -d`),
open port 27017 in the firewall only for your own IP, and use
`mongodb://shotboard:<password>@<vm-ip>:27017/shotboard?authSource=admin`.

| Problem | Cause |
|---|---|
| `MongoTimeoutException` after 30 s on startup | this computer's IP is not in *Network Access* (or the network blocks port 27017) |
| `Authentication failed` | wrong user or password |
| `The connection string is invalid` | a special character in the password (`@ : / ? # [ ] %`) must be URL-encoded: `@` → `%40`, `#` → `%23` |
| `Failed looking up SRV record` | the DNS server of the network does not answer SRV queries (`mongodb+srv://`): use another DNS server, e.g. 8.8.8.8 |

### Where the data is stored

| Data | Location | Reset |
|---|---|---|
| Movies, scenes, shots | MongoDB database `shotboard`: collections `movies`, `scenes`, `shots` and `counters` | drop the database (MongoDB Compass or `mongosh shotboard --eval "db.dropDatabase()"`) |
| Storyboard frames | the same database, in **GridFS**: `fs.files` (name `shot-<id>.png\|jpg`, size, upload date, type) and `fs.chunks` (the bytes, in pieces of 255 KB) | dropped together with the database |

Nothing is stored on the computer that runs the application, so it can be started on another computer with the same
connection string and shows the same movies and images. The shot document keeps only the frame's **filename**,
which is the name of the file in GridFS. (Frames uploaded before this change, in `uploads/frames/`, are not
imported: upload them again.)

To look at the data, connect **MongoDB Compass** (*New connection*, paste the same connection string as the
application) or `mongosh "<connection string>"`, or open *Data Explorer* (*Browse Collections*) in Atlas, and open
the `shotboard` database. Each scene and shot is its own document that points to its parent
(`movieId`, `sceneId`); the unique indexes `{movieId, number}` and `{sceneId, number}` keep the numbers unique.
The ids stay numbers (1, 2, 3...) thanks to the `counters` collection, so the URLs and the JSON are the same as
with the original H2 database.

### Tests

```bash
cd Proj
./mvnw test                              # the unit tests: a few seconds, no Docker, no database
./mvnw verify                            # all the tests + the coverage check
./mvnw verify "-Dit.groups=regression"   # the unit tests, then only the non-regression tests
./mvnw verify "-Dit.groups=validation"   # the unit tests, then only the validation tests
./mvnw verify -Pe2e                      # all the tests + the web interface in a real browser (see below)
./mvnw verify -Premote                   # the unit tests, then the test against the remote database (see below)

./mvnw test "-Dtest=ShotCommandsTests"                     # one unit test class
./mvnw verify "-Dit.test=GoldenMasterRegressionTests"      # one class of the others
```

(The quotes are needed in PowerShell.) The build has two test steps, separated by the JUnit 5 tags: **Surefire** runs
the unit tests in the `test` phase, **Failsafe** runs the tests that need the application and a MongoDB in the
`integration-test` phase. A test class without a tag runs with the unit tests, so it cannot be forgotten.

The integration, non-regression, validation and end-to-end tests need a MongoDB server, chosen by `MongoTestSupport`:

* by default **Testcontainers** starts a `mongo:8` container (Docker must be running) and removes it at the end;
* without Docker, point the tests to a MongoDB of your own:
  `SHOTBOARD_TEST_MONGO_URI=mongodb://localhost:27017 ./mvnw verify`
  (PowerShell: `$env:SHOTBOARD_TEST_MONGO_URI="mongodb://localhost:27017"; ./mvnw verify`).

Every Spring test context gets its own empty database, `shotboard_test_<random>`, dropped when the tests end, so
the tests never touch your real data (movies or frames). The `test` profile
(`src/test/resources/application-test.properties`) turns off the demo movie. Every integration test class is annotated
with `@ShotBoardIntegrationTest` (application on a random port + `test` profile + `MongoTestSupport`), so the
test database is configured in one place.

| Kind | Where | Tag | What it checks |
|---|---|---|---|
| Unit | `commands/`, `controllers/`, `models/`, `observer/`, `persistence/`, `storage/`, `strategy/`, `visitor/` | `unit` | single classes, without Spring and without a database (see below) |
| Integration | `src/test/java/com/shotboard/**/*IntegrationTests.java` | `integration` | each endpoint over HTTP, with the real application and database; `MongoAdaptersIntegrationTests` checks the documents in MongoDB (numeric ids, links, cascade delete, unique indexes), `FrameStorageIntegrationTests` the images in GridFS (metadata, chunks, replace, delete) |
| Non-regression | `src/test/java/com/shotboard/regression/` | `regression` | the REST API behaves exactly as before a refactoring (see below) |
| Validation | `src/test/java/com/shotboard/validation/` | `validation` | the application does what the user asked for: one scenario per requirement (see below) |
| End-to-end | `src/test/java/com/shotboard/e2e/` | `e2e` | the web interface, in a real browser; not part of `./mvnw verify` (see below) |
| Remote database | `src/test/java/com/shotboard/remote/` | `remote` | the application on the real remote MongoDB (Atlas, a VM); not part of `./mvnw verify` |

#### Unit tests and code coverage

JUnit 5 tests of one class at a time; everything around it is a **Mockito** mock.

* **Commands**: every command with mock repositories and a mock frame storage. Besides the result they check what must
  *not* happen (`never()`: nothing is saved when the data is invalid) and the order (`InOrder`: an image is deleted
  only after the database delete succeeded). `CommandContextTests` covers the validation helpers with their boundary
  values (`@ParameterizedTest`: 2000 / 2001 characters, 0, -1). `CommandsTests` runs the commands together, on
  in-memory repositories.
* **Persistence**: the three adapters (insert or replace, cascades, order of the deletes), `StoryboardAssembler` (the
  tree rebuilt from flat documents, with three queries), `DocumentMapper` (no field lost), `SequenceGenerator` (one
  atomic increment).
* **Storage**: accepted and rejected files, PNG→JPG replacement, a failed upload keeps the old image, the lazy proxy.
* **Others**: the models (labels, codes, links), the visitors, the strategies, the observers (a browser that is gone
  does not fail the request) and the error responses.

**JaCoCo** measures the coverage. Open in a browser after a run:

| Report | Made by | Covers |
|---|---|---|
| `target/site/jacoco/index.html` | `./mvnw test` | the unit tests alone |
| `target/site/jacoco-all/index.html` | `./mvnw verify` | all the tests |

`./mvnw verify` fails if the unit tests alone cover less than **80% of the lines** in any of the packages `commands`,
`persistence`, `persistence.mongo`, `storage`, `strategy` and `visitor`. The controllers are not in the list: they only
translate HTTP to commands and are tested over HTTP by the integration tests.

#### Validation tests

They check the **requirements**, not the code. [`docs/VALIDATION_PLAN.md`](docs/VALIDATION_PLAN.md) lists the 20
requirements taken from the project idea (`REQ-01` ... `REQ-20`) and the traceability matrix requirement → test → result.

* **Acceptance tests** (`validation/`): black-box *Given / When / Then* scenarios, only through HTTP, one class for each
  functionality (`add`, `view`, `summary`) and one for the non-functional requirements. For example, the test of
  `REQ-16` starts the application, creates a storyboard, stops the application, starts it again and expects the same
  storyboard and image.
* **End-to-end tests** (`e2e/`): **Playwright** opens the web interface in Chromium, without a window, and clicks and
  types like a user: plans a movie from the first form to the summary, deletes a shot, corrects a wrong form, and
  watches a change made in one tab appear in the other. When a test fails, `target/e2e-screenshots/` contains a
  picture of every open tab.

```bash
./mvnw verify -Pe2e                      # all the tests, then the ones in the browser
./mvnw verify -Pe2e "-Dit.groups=e2e"    # the unit tests, then only the ones in the browser
```

The first run with `-Pe2e` downloads the Playwright driver (about 230 MB) and Chromium; the next ones use the copies
kept on this computer. Without the profile nothing of this is downloaded.

#### HTML reports

After a run, this turns its results into web pages (it does not run the tests again):

```bash
./mvnw surefire-report:report-only surefire-report:failsafe-report-only
```

`target/reports/surefire.html` has the unit tests, `target/reports/failsafe.html` the others
(the validation tests with the id of their requirement).

#### Test against the remote database

`RemoteMongoConnectionTests` starts the application with the real connection string (`MONGODB_URI` or
`shotboard-secrets.properties`) but on the database `shotboard_test`, so the real data in `shotboard` is never
touched; the database is dropped at the end. It checks that the configured server is the one used and answers a
`ping`, that `/actuator/health` sees it, and creates, reads, updates and deletes a movie with a scene, a shot and its storyboard frame
through the REST API, looking at the documents in the remote collections. It needs the network and the password,
so it is not part of `./mvnw verify` (tag `remote`) and runs only with `./mvnw verify -Premote`; without a
connection string it is skipped.

#### Non-regression tests

They protect the REST API contract while the persistence layer is replaced. They use **only HTTP**, never the
repositories, the database or the disk, so they stay valid whatever database the application uses. They were
recorded on H2 + JPA and pass **unchanged** on MongoDB: this is the proof that the move to MongoDB did not change
the behaviour of the application.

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
./mvnw verify "-Dit.groups=regression" "-Dregression.record=true"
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
├── docker-compose.yml                  MongoDB 8 in Docker, for this computer or a VM
├── shotboard-secrets.properties.example  template of shotboard-secrets.properties (MONGODB_URI, never committed)
├── PROJECT_IDEA.md                     the original project idea
├── docs/VALIDATION_PLAN.md             the requirements and the tests that validate them
└── src/
    ├── main/java/com/shotboard/
    │   ├── ShotBoardApplication.java   entry point + CORS configuration
    │   ├── DemoDataSeeder.java         creates "The Last Train" in an empty database
    │   ├── models/        Movie, Scene, Shot (plain objects, Composite), StoryElement, CameraAngle, TimeOfDay
    │   ├── persistence/   CrudRepository / ChildCrudRepository (Adapter targets) and the three adapters
    │   │   └── mongo/     Movie/Scene/ShotDocument, Spring Data MongoDB repositories, SequenceGenerator (numeric ids),
    │   │                  DocumentMapper (model <-> document), StoryboardAssembler (rebuilds the Movie -> Scene -> Shot tree),
    │   │                  MongoConnectionInfo (logs which MongoDB is used, password masked)
    │   ├── commands/      Command, CommandContext and one command per operation
    │   ├── controllers/   REST controllers, SSE endpoint, exceptions and ApiExceptionHandler
    │   ├── visitor/       StoryVisitor, TreeBuilderVisitor, SummaryVisitor
    │   ├── strategy/      ShotGroupingStrategy and the location / camera angle / time of day groupings
    │   ├── storage/       FrameStorage (MongoDB GridFS), FrameImage, RealFrameImage, FrameImageProxy
    │   ├── observer/      Subject, Observer, StoryboardChangeSubject, SseObserver, StoryboardChange
    │   └── dto/           TreeNode, MovieSummary, SceneSummary, GroupSummary
    ├── main/resources/
    │   ├── application.properties
    │   └── static/        index.html, css/style.css, js/api.js, js/app.js
    ├── test/java/         integration tests (HTTP on a random port), regression/ (non-regression tests), unit tests,
    │                      validation/ (acceptance tests), e2e/ (the web interface in a browser),
    │                      remote/ (test against the remote database),
    │                      MongoTestSupport (throwaway MongoDB database for every test context)
    └── test/resources/    application-test.properties, regression/golden/ (recorded API responses)
```

## Design patterns

| Pattern | Where | Participants |
|---|---|---|
| **Composite** | `models/` | `StoryElement` (component), `Movie` and `Scene` (composites), `Shot` (leaf) |
| **Visitor** | `visitor/` | `StoryVisitor` (visitor), `TreeBuilderVisitor` and `SummaryVisitor` (concrete visitors), `Movie` / `Scene` / `Shot` (elements, `accept`) |
| **Strategy** | `strategy/` | `ShotGroupingStrategy` (strategy), `GroupByLocationStrategy`, `GroupByCameraAngleStrategy`, `GroupByTimeOfDayStrategy` (concrete strategies), `SummaryVisitor` (context). A new grouping is one new `@Component` class |
| **Proxy** | `storage/` | `FrameImage` (subject), `RealFrameImage` (real subject, reads the bytes), `FrameImageProxy` (virtual proxy: answers the metadata from `fs.files` and downloads the bytes from `fs.chunks` only when needed, so a `304 Not Modified` never downloads the image from the remote database) |
| **Adapter** | `persistence/` | `CrudRepository` / `ChildCrudRepository` (targets), `MoviesRepositoryAdapter`, `ScenesRepositoryAdapter`, `ShotsRepositoryAdapter` (adapters), the Spring Data MongoDB repositories `MongoMoviesRepository`, `MongoScenesRepository`, `MongoShotsRepository` (adaptees). Moving from JPA + H2 to MongoDB replaced only the adaptees and the adapters: the commands, visitors, strategies and UI did not change, and the controllers only got one more error handler (a duplicate number → 409) |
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
| #19 | `proj-mongodb` | persistence on MongoDB: document repositories behind the same adapters |
| #20 | `proj-remote-db` | remote database: MongoDB Atlas connection, health check and remote test |
| #21 | `proj-gridfs-frames` | storyboard frames stored in MongoDB GridFS instead of the local disk |
| #22 | `proj-unit-tests` | unit tests with JUnit 5 and Mockito, separate unit / integration test steps, JaCoCo coverage |
| #23 | `proj-validation-tests` | validation plan, acceptance tests for every requirement, end-to-end tests of the web interface |
| #24 | `proj-final-docs` | final documentation and the report of the complete verification |
