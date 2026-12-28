package com.shotboard;

import org.junit.jupiter.api.Tag;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.annotation.AliasFor;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Configuration shared by every integration test: the whole application started on a random port,
 * with the {@code test} profile (see {@code application-test.properties}) and its own empty MongoDB database
 * (see {@link MongoTestSupport}).
 * <p>
 * The test classes depend only on this annotation, so the database used by the tests is configured
 * in a single place: changing the persistence layer does not touch the tests themselves.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@ContextConfiguration(initializers = MongoTestSupport.class)
@Tag("integration")
public @interface ShotBoardIntegrationTest {

    /**
     * Extra Spring properties for this test class only (it then gets its own application context).
     */
    @AliasFor(annotation = SpringBootTest.class, attribute = "properties")
    String[] properties() default {};
}
