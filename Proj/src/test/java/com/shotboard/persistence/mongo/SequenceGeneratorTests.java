package com.shotboard.persistence.mongo;

import org.bson.Document;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoOperations;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.UpdateDefinition;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests of the numeric ids: the operation sent to MongoDB must be one atomic increment.
 */
@Tag("unit")
class SequenceGeneratorTests {

    private final MongoOperations mongo = mock(MongoOperations.class);
    private final SequenceGenerator generator = new SequenceGenerator(mongo);

    @Test
    void theNextIdIsAnAtomicIncrementOfTheCounterOfTheSequence() {
        ArgumentCaptor<Query> query = ArgumentCaptor.forClass(Query.class);
        ArgumentCaptor<UpdateDefinition> update = ArgumentCaptor.forClass(UpdateDefinition.class);
        ArgumentCaptor<FindAndModifyOptions> options = ArgumentCaptor.forClass(FindAndModifyOptions.class);
        when(mongo.findAndModify(any(Query.class), any(UpdateDefinition.class), any(FindAndModifyOptions.class),
                eq(SequenceGenerator.Counter.class), eq("counters")))
                .thenReturn(new SequenceGenerator.Counter("shots", 13));

        assertEquals(13, generator.next("shots"));

        verify(mongo).findAndModify(query.capture(), update.capture(), options.capture(),
                eq(SequenceGenerator.Counter.class), eq("counters"));
        assertEquals(new Document("_id", "shots"), query.getValue().getQueryObject());
        assertEquals(new Document("$inc", new Document("seq", 1L)), update.getValue().getUpdateObject());
        assertTrue(options.getValue().isReturnNew(), "the value after the increment is needed");
        assertTrue(options.getValue().isUpsert(), "the first call creates the counter");
    }

    @Test
    void aMissingCounterIsAnErrorInsteadOfAWrongId() {
        assertThrows(NullPointerException.class, () -> generator.next("shots"));
    }
}
