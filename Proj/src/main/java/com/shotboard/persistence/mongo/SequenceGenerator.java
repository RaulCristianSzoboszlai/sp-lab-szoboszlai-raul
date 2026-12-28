package com.shotboard.persistence.mongo;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoOperations;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

import java.util.Objects;

/**
 * Numeric auto-increment ids for MongoDB (which would otherwise generate ObjectIds), so the REST API,
 * the URLs ({@code /api/shots/12/frame}) and the frame filenames ({@code shot-12.png}) stay exactly as before.
 * <p>
 * One document per collection in {@code counters}: {@code {_id: "shots", seq: 12}}. Each call runs
 * {@code findAndModify} with {@code $inc} and {@code upsert}, a single atomic operation on the server,
 * so two concurrent requests never receive the same id.
 */
@Component
public class SequenceGenerator {

    public static final String COLLECTION = "counters";

    private final MongoOperations mongo;

    public SequenceGenerator(MongoOperations mongo) {
        this.mongo = mongo;
    }

    /**
     * The next id of the given sequence (1 for the first call), usually the name of a collection.
     */
    public long next(String sequence) {
        Counter counter = mongo.findAndModify(
                Query.query(Criteria.where("_id").is(sequence)),
                new Update().inc("seq", 1L),
                FindAndModifyOptions.options().returnNew(true).upsert(true),
                Counter.class,
                COLLECTION);
        return Objects.requireNonNull(counter, "the counter document was not created").seq();
    }

    /**
     * A document of the {@code counters} collection.
     */
    public record Counter(@Id String id, long seq) {
    }
}
