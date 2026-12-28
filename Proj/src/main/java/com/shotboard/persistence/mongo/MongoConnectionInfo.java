package com.shotboard.persistence.mongo;

import com.mongodb.ConnectionString;
import com.mongodb.MongoClientSettings;
import org.bson.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.mongodb.autoconfigure.MongoClientSettingsBuilderCustomizer;
import org.springframework.boot.mongodb.autoconfigure.MongoConnectionDetails;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Says in the log which MongoDB the application uses, so it is clear at once that the database is not on this
 * computer. The password is never written to the log.
 * <pre>
 * Connecting to MongoDB at cluster0.xxxxx.mongodb.net (remote, MongoDB Atlas):
 *     mongodb+srv://shotboard-app:****@cluster0.xxxxx.mongodb.net/shotboard?retryWrites=true&amp;w=majority
 * Connected to MongoDB at cluster0.xxxxx.mongodb.net (remote, MongoDB Atlas), database shotboard, ping 38 ms
 * </pre>
 * The first line is written when the MongoDB client is created, before the first connection (Spring Data creates
 * the unique indexes on startup, so a wrong password or an IP not allowed in Atlas stops the application right
 * after it, and the log still says where it tried to connect). The second one, after startup, before
 * {@code DemoDataSeeder}.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE) // the "Connected" line comes before DemoDataSeeder
public class MongoConnectionInfo implements MongoClientSettingsBuilderCustomizer, ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(MongoConnectionInfo.class);

    private static final Set<String> LOCAL_HOSTS = Set.of("localhost", "127.0.0.1", "::1", "[::1]", "0.0.0.0");

    private final ConnectionString connectionString;
    // the template is created from the client this class customizes, so it is looked up only when needed
    private final ObjectProvider<MongoTemplate> mongo;

    public MongoConnectionInfo(MongoConnectionDetails connectionDetails, ObjectProvider<MongoTemplate> mongo) {
        this.connectionString = connectionDetails.getConnectionString();
        this.mongo = mongo;
    }

    /**
     * Called by Spring Boot when it builds the {@code MongoClient}: only logs, changes no setting.
     */
    @Override
    public void customize(MongoClientSettings.Builder settings) {
        log.info("Connecting to MongoDB at {}: {}", describe(connectionString),
                mask(connectionString.getConnectionString()));
    }

    @Override
    public void run(ApplicationArguments args) {
        MongoTemplate template = mongo.getObject();
        long start = System.nanoTime();
        template.executeCommand(new Document("ping", 1));
        long millis = (System.nanoTime() - start) / 1_000_000;
        log.info("Connected to MongoDB at {}, database {}, ping {} ms",
                describe(connectionString), template.getDb().getName(), millis);
    }

    /**
     * {@code cluster0.xxxxx.mongodb.net (remote, MongoDB Atlas)}, {@code localhost:27017 (this computer)}.
     */
    public static String describe(ConnectionString connectionString) {
        List<String> hosts = connectionString.getHosts();
        String place;
        if (isLocal(hosts)) {
            place = "this computer";
        } else if (hosts.stream().anyMatch(host -> host.toLowerCase(Locale.ROOT).contains(".mongodb.net"))) {
            place = "remote, MongoDB Atlas";
        } else {
            place = "remote";
        }
        return String.join(", ", hosts) + " (" + place + ")";
    }

    static boolean isLocal(List<String> hosts) {
        return hosts.stream().allMatch(host -> LOCAL_HOSTS.contains(hostName(host).toLowerCase(Locale.ROOT)));
    }

    /**
     * {@code localhost:27017} → {@code localhost}, {@code [::1]:27017} → {@code [::1]}.
     */
    private static String hostName(String host) {
        if (host.startsWith("[")) {
            int end = host.indexOf(']');
            return end < 0 ? host : host.substring(0, end + 1);
        }
        int colon = host.lastIndexOf(':');
        return colon < 0 ? host : host.substring(0, colon);
    }

    /**
     * The connection string with the password replaced by {@code ****}:
     * {@code mongodb+srv://user:<password>@host/db} → {@code mongodb+srv://user:****@host/db}.
     * (The MongoDB driver accepts the special characters of a password only URL-encoded, so the
     * user and the password always end at the last {@code @} before the first {@code /} or {@code ?}.)
     */
    public static String mask(String uri) {
        int scheme = uri.indexOf("://");
        if (scheme < 0) {
            return uri;
        }
        int credentialsStart = scheme + 3;
        int authorityEnd = uri.length();
        for (char separator : new char[]{'/', '?'}) {
            int index = uri.indexOf(separator, credentialsStart);
            if (index >= 0 && index < authorityEnd) {
                authorityEnd = index;
            }
        }
        int at = uri.lastIndexOf('@', authorityEnd);
        int colon = uri.indexOf(':', credentialsStart);
        if (at < credentialsStart || colon < 0 || colon > at) {
            return uri; // no password
        }
        return uri.substring(0, colon) + ":****" + uri.substring(at);
    }
}
