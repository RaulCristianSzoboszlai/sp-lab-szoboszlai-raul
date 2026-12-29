# ShotBoard: validation plan

Validation answers the question *"does the application do what the user asked for?"*. This document lists the
requirements, says which tests check each of them, and records the result of the last complete run.

The requirements come from [`PROJECT_IDEA.md`](../PROJECT_IDEA.md) (section 3, *Functionalities*, and the storyboard
frame rules in section 5) and from the assignment that moved the database to another machine.

## How the validation is done

| Kind | Where | Run with |
|---|---|---|
| **Acceptance tests**: black-box, only through HTTP, each one a *Given / When / Then* scenario | `src/test/java/com/shotboard/validation/` | `./mvnw verify` (only them: `./mvnw verify "-Dit.groups=validation"`) |
| **End-to-end tests**: a real Chromium browser clicks and types in the web interface | `src/test/java/com/shotboard/e2e/` | `./mvnw verify -Pe2e` (only them: `./mvnw verify -Pe2e "-Dit.groups=e2e"`) |
| **Remote database test**: the application on the real remote MongoDB | `src/test/java/com/shotboard/remote/` | `./mvnw verify -Premote` |

The name of every acceptance and end-to-end test starts with the requirement it checks (`REQ-07: ...`), so a failed
test says directly which requirement is not met. A requirement is **accepted** when all its tests pass.

## Requirements

### `<add>`

| Id | Requirement |
|---|---|
| REQ-01 | A user can create a movie with a title, genre, director and description. |
| REQ-02 | A user can add scenes to a movie (title, description, time of day). Without a number, a scene gets the next one. |
| REQ-03 | A user can add shots to a scene, with description, dialogue, camera angle, duration and location. |
| REQ-04 | The storyboard image of a shot is optional; it can be uploaded, replaced and removed. |
| REQ-05 | A user can edit any element: movie, scene, shot. |
| REQ-06 | A user can delete any element; everything below it in the tree is deleted too. |

### `<view>`

| Id | Requirement |
|---|---|
| REQ-07 | A user can list all the movies. |
| REQ-08 | A user can view a movie as an expandable tree Movie → Scenes → Shots, in the order of the story. |
| REQ-09 | A user can view the details of a single shot, including its storyboard frame. |

### `<summary>`

| Id | Requirement |
|---|---|
| REQ-10 | The summary shows the total estimated runtime: the sum of all the shot durations. |
| REQ-11 | The summary shows the number of scenes and shots. |
| REQ-12 | The summary shows the shots per scene and the longest scene. |
| REQ-13 | The summary groups the shots by location. |
| REQ-14 | The summary groups the shots by camera angle. |

### Non-functional

| Id | Requirement |
|---|---|
| REQ-15 | The database runs on another machine than the application (MongoDB Atlas, a VM or a server). |
| REQ-16 | All the data, images included, is still there after the application is restarted. |
| REQ-17 | A storyboard frame is a PNG or JPG image of at most 5 MB; any other file is refused. |
| REQ-18 | A change made in one browser appears in the others right away, without a reload. |
| REQ-19 | Wrong data is refused with a clear message, and changes nothing. |
| REQ-20 | All of this can be done from a web interface, in a browser. |

## Last complete run

2026-12-29, on Windows 11. All 20 requirements are accepted.

| Command | Database | Tests | Failed |
|---|---|---|---|
| `./mvnw clean verify -Pe2e` | `mongo:8` in Docker (Testcontainers) | 314: 154 unit, 45 integration, 93 non-regression, 18 validation, 4 end-to-end | 0 |
| `./mvnw verify -Premote` | MongoDB Atlas, database `shotboard_test` | 3 remote (after the same 154 unit tests) | 0 |

The packaged application (`java -jar`) was also started against MongoDB Atlas, on a temporary database, and used
through the web interface in a browser: the demo movie, a new shot that appears in a second tab, its image, the
summary, the same data after a restart of the application, and deleting the shot together with its image.

## Traceability matrix

Results of the run above.

| Requirement | Tests | Result |
|---|---|---|
| REQ-01 | `AddFeatureValidationTests.createAMovie` · `WebInterfaceE2eTests.planAMovieFromStartToEnd` | ✅ passed |
| REQ-02 | `AddFeatureValidationTests.addScenesToAMovie` · `WebInterfaceE2eTests.planAMovieFromStartToEnd` | ✅ passed |
| REQ-03 | `AddFeatureValidationTests.addShotsToAScene` · `WebInterfaceE2eTests.planAMovieFromStartToEnd` | ✅ passed |
| REQ-04 | `AddFeatureValidationTests.uploadAStoryboardImage` · `WebInterfaceE2eTests.planAMovieFromStartToEnd` | ✅ passed |
| REQ-05 | `AddFeatureValidationTests.editEveryElement` | ✅ passed |
| REQ-06 | `AddFeatureValidationTests.deleteEveryElement` · `WebInterfaceE2eTests.deleteAShot` | ✅ passed |
| REQ-07 | `ViewFeatureValidationTests.listAllMovies` | ✅ passed |
| REQ-08 | `ViewFeatureValidationTests.viewAMovieAsATree` · `WebInterfaceE2eTests.planAMovieFromStartToEnd` (closing and opening a scene) | ✅ passed |
| REQ-09 | `ViewFeatureValidationTests.viewASingleShot` · `WebInterfaceE2eTests.planAMovieFromStartToEnd` | ✅ passed |
| REQ-10 | `SummaryFeatureValidationTests.totalRuntime` · `WebInterfaceE2eTests.planAMovieFromStartToEnd` | ✅ passed |
| REQ-11 | `SummaryFeatureValidationTests.numberOfScenesAndShots` · `WebInterfaceE2eTests.planAMovieFromStartToEnd` | ✅ passed |
| REQ-12 | `SummaryFeatureValidationTests.shotsPerSceneAndLongestScene` · `WebInterfaceE2eTests.planAMovieFromStartToEnd` | ✅ passed |
| REQ-13 | `SummaryFeatureValidationTests.shotsGroupedByLocation` · `WebInterfaceE2eTests.planAMovieFromStartToEnd` | ✅ passed |
| REQ-14 | `SummaryFeatureValidationTests.shotsGroupedByCameraAngle` | ✅ passed |
| REQ-15 | `RemoteMongoConnectionTests` (the whole class) | ✅ passed |
| REQ-16 | `NonFunctionalValidationTests.theDataSurvivesARestart` | ✅ passed |
| REQ-17 | `NonFunctionalValidationTests.onlySmallPngAndJpgImagesAreAccepted` | ✅ passed |
| REQ-18 | `NonFunctionalValidationTests.changesAreSentToTheOtherBrowsers` · `WebInterfaceE2eTests.aChangeInOneTabAppearsInTheOther` | ✅ passed |
| REQ-19 | `NonFunctionalValidationTests.errorsAreClear` · `WebInterfaceE2eTests.aWrongFormCanBeCorrected` | ✅ passed |
| REQ-20 | `WebInterfaceE2eTests` (the whole class) | ✅ passed |

The other tests (unit, integration, non-regression) check the same functionality in more detail; they are described in
the [`README`](../README.md#tests) and are not repeated here.
