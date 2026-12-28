package com.shotboard.persistence.mongo;

import com.mongodb.ConnectionString;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * What the startup log says about the database: where it is and the connection string without the password.
 */
class MongoConnectionInfoTests {

    @Test
    void thePasswordIsMasked() {
        assertEquals("mongodb+srv://shotboard-app:****@cluster0.ab1cd.mongodb.net/shotboard?retryWrites=true&w=majority",
                MongoConnectionInfo.mask(
                        "mongodb+srv://shotboard-app:S3cret@cluster0.ab1cd.mongodb.net/shotboard?retryWrites=true&w=majority"));
        assertEquals("mongodb://shotboard:****@10.0.0.5:27017,10.0.0.6:27017/shotboard?authSource=admin",
                MongoConnectionInfo.mask("mongodb://shotboard:p%40ss%2Fword@10.0.0.5:27017,10.0.0.6:27017/shotboard?authSource=admin"));
        assertEquals("mongodb://user:****@host", MongoConnectionInfo.mask("mongodb://user:secret@host"));
    }

    @Test
    void aConnectionStringWithoutPasswordIsLeftAsItIs() {
        assertEquals("mongodb://localhost:27017/shotboard", MongoConnectionInfo.mask("mongodb://localhost:27017/shotboard"));
        assertEquals("mongodb://user@host/db", MongoConnectionInfo.mask("mongodb://user@host/db"));
        assertEquals("mongodb://host/db?appName=a:b", MongoConnectionInfo.mask("mongodb://host/db?appName=a:b"));
    }

    @Test
    void theMaskedStringNeverContainsThePassword() {
        String uri = "mongodb+srv://app:Tr0ub4dor%263@cluster0.xyz.mongodb.net/shotboard";
        assertFalse(MongoConnectionInfo.mask(uri).contains("Tr0ub4dor"));
    }

    @Test
    void theLogSaysWhetherTheDatabaseIsOnThisComputerOrRemote() {
        assertEquals("localhost:27017 (this computer)",
                MongoConnectionInfo.describe(new ConnectionString("mongodb://localhost:27017/shotboard")));
        assertEquals("127.0.0.1:27018 (this computer)",
                MongoConnectionInfo.describe(new ConnectionString("mongodb://127.0.0.1:27018")));
        assertEquals("cluster0.ab1cd.mongodb.net (remote, MongoDB Atlas)",
                MongoConnectionInfo.describe(new ConnectionString("mongodb+srv://u:p@cluster0.ab1cd.mongodb.net/shotboard")));
        assertEquals("db.example.org:27017 (remote)",
                MongoConnectionInfo.describe(new ConnectionString("mongodb://u:p@db.example.org:27017/shotboard")));
    }
}
