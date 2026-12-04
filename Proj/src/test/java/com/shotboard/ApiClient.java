package com.shotboard;

import org.springframework.core.env.Environment;

import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Small HTTP helper shared by the integration tests (calls the app started on a random port).
 */
public class ApiClient {

    private final Environment environment;
    private final HttpClient client = HttpClient.newHttpClient();

    public ApiClient(Environment environment) {
        this.environment = environment;
    }

    public String baseUrl() {
        return "http://localhost:" + environment.getProperty("local.server.port");
    }

    public HttpResponse<String> send(String method, String path, String body) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(baseUrl() + path))
                .header("Content-Type", "application/json");
        builder.method(method, body == null
                ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(body));
        return client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    /**
     * GET returning the raw bytes, with optional extra headers (name, value, name, value, ...).
     */
    public HttpResponse<byte[]> getBytes(String path, String... headers) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(baseUrl() + path)).GET();
        for (int i = 0; i + 1 < headers.length; i += 2) {
            builder.header(headers[i], headers[i + 1]);
        }
        return client.send(builder.build(), HttpResponse.BodyHandlers.ofByteArray());
    }

    /**
     * POST multipart/form-data with a single file in the given field.
     */
    public HttpResponse<String> upload(String path, String field, String filename, String contentType,
                                       byte[] content) throws Exception {
        String boundary = "----ShotBoardBoundary" + System.nanoTime();
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        String partHeader = "--" + boundary + "\r\n"
                + "Content-Disposition: form-data; name=\"" + field + "\"; filename=\"" + filename + "\"\r\n"
                + "Content-Type: " + contentType + "\r\n\r\n";
        body.write(partHeader.getBytes(StandardCharsets.UTF_8));
        body.write(content);
        body.write(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));
        HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl() + path))
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray()))
                .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    /**
     * Id of a created resource, taken from the Location header of a 201 response.
     */
    public static long idFromLocation(HttpResponse<?> created) {
        String location = created.headers().firstValue("Location").orElseThrow();
        return Long.parseLong(location.substring(location.lastIndexOf('/') + 1));
    }

    /**
     * Value of the first numeric JSON property with the given name.
     */
    public static long jsonNumber(String json, String property) {
        Matcher matcher = Pattern.compile("\"" + property + "\":(-?\\d+)").matcher(json);
        if (!matcher.find()) {
            throw new AssertionError("No numeric property '" + property + "' in " + json);
        }
        return Long.parseLong(matcher.group(1));
    }
}
