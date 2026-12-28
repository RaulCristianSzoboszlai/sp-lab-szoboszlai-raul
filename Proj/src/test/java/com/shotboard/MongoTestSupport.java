package com.shotboard;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.test.util.TestPropertyValues;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ApplicationListener;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.testcontainers.mongodb.MongoDBContainer;

import java.util.UUID;

/**
 * Gives every Spring test context its own empty MongoDB database (the equivalent of the old in-memory H2):
 * {@code shotboard_test_<random>}, dropped when the context is closed.
 * <p>
 * The MongoDB server is, in this order:
 * <ol>
 *     <li>the one in the {@code SHOTBOARD_TEST_MONGO_URI} environment variable, e.g.
 *     {@code mongodb://localhost:27017} (a MongoDB installed on this computer, no Docker needed);</li>
 *     <li>otherwise a {@code mongo:8} container started by Testcontainers (Docker must be running),
 *     shared by all the test classes and removed when the tests end.</li>
 * </ol>
 * Registered once, in {@link ShotBoardIntegrationTest}, so no test class knows which database it runs on.
 */
public class MongoTestSupport implements ApplicationContextInitializer<ConfigurableApplicationContext> {

    public static final String URI_VARIABLE = "SHOTBOARD_TEST_MONGO_URI";
    public static final String DATABASE_PREFIX = "shotboard_test_";

    private static final Logger log = LoggerFactory.getLogger(MongoTestSupport.class);

    private static MongoDBContainer container;

    @Override
    public void initialize(ConfigurableApplicationContext context) {
        String database = DATABASE_PREFIX + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        TestPropertyValues.of(
                "spring.mongodb.uri=" + serverUri(),
                // takes precedence over a database name written in the URI
                "spring.mongodb.database=" + database
        ).applyTo(context);
        context.addApplicationListener((ApplicationListener<ContextClosedEvent>) event -> dropDatabase(event, database));
    }

    private static synchronized String serverUri() {
        String external = System.getenv(URI_VARIABLE);
        if (external != null && !external.isBlank()) {
            return external.trim();
        }
        if (container == null) {
            container = new MongoDBContainer("mongo:8");
            container.start();
        }
        return container.getConnectionString();
    }

    private static void dropDatabase(ContextClosedEvent event, String database) {
        try {
            event.getApplicationContext().getBean(MongoTemplate.class).getDb().drop();
        } catch (RuntimeException e) {
            // at the very end of the run the container may already be gone together with its data
            log.debug("Could not drop the test database {}", database, e);
        }
    }
}
