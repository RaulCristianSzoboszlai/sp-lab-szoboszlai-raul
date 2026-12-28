package com.shotboard.regression;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Replaces the real database ids in a JSON response with stable labels, so the response can be compared
 * with a golden file recorded in another run (or on another database):
 * {@code 12 -> "<shot:1.2>"}, {@code "/api/shots/12/frame" -> "/api/shots/<shot:1.2>/frame"},
 * {@code "shot-12.png" -> "shot-<shot:1.2>.png"}.
 * <p>
 * An id that is not part of the fixture makes the normalization fail: the golden master must not
 * depend on data created by other tests.
 */
final class JsonNormalizer {

    private static final Pattern API_PATH = Pattern.compile("/api/(movies|scenes|shots)/(\\d+)");
    private static final Pattern FRAME_FILE = Pattern.compile("shot-(\\d+)\\.(png|jpg)");

    private final Map<String, Map<Long, String>> labels = new HashMap<>();

    /**
     * @param kind {@code movie}, {@code scene} or {@code shot}
     */
    void register(String kind, long id, String label) {
        labels.computeIfAbsent(kind, k -> new HashMap<>()).put(id, "<" + kind + ":" + label + ">");
    }

    String label(String kind, long id) {
        String label = labels.getOrDefault(kind, Map.of()).get(id);
        if (label == null) {
            throw new AssertionError("The response contains the " + kind + " id " + id
                    + ", which was not created by the regression fixture");
        }
        return label;
    }

    /**
     * A normalized copy of the node; the node itself is not changed.
     */
    JsonNode normalize(JsonNode node) {
        JsonNode copy = node.deepCopy();
        normalizeInPlace(copy);
        return copy;
    }

    /**
     * Replaces the ids in an URL path, e.g. a {@code Location} header or a {@code frameUrl}.
     */
    String normalizePath(String path) {
        Matcher matcher = API_PATH.matcher(path);
        StringBuilder result = new StringBuilder();
        while (matcher.find()) {
            String kind = switch (matcher.group(1)) {
                case "movies" -> "movie";
                case "scenes" -> "scene";
                default -> "shot";
            };
            String replacement = "/api/" + matcher.group(1) + "/" + label(kind, Long.parseLong(matcher.group(2)));
            matcher.appendReplacement(result, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(result);
        return result.toString();
    }

    private void normalizeInPlace(JsonNode node) {
        if (node instanceof ArrayNode array) {
            array.forEach(this::normalizeInPlace);
        } else if (node instanceof ObjectNode object) {
            normalizeObject(object);
        }
    }

    private void normalizeObject(ObjectNode object) {
        for (Map.Entry<String, JsonNode> property : object.properties()) {
            String name = property.getKey();
            JsonNode value = property.getValue();
            if (value.isNumber()) {
                String kind = switch (name) {
                    case "id" -> kindOf(object);
                    case "movieId" -> "movie";
                    case "sceneId" -> "scene";
                    case "shotId" -> "shot";
                    case "entityId" -> entityKind(object);
                    default -> null;
                };
                if (kind != null) {
                    property.setValue(object.stringNode(label(kind, value.asLong())));
                }
            } else if (value.isString() && name.equals("frameUrl")) {
                property.setValue(object.stringNode(normalizePath(value.asString())));
            } else if (value.isString() && name.equals("frameImage")) {
                property.setValue(object.stringNode(normalizeFrameFile(value.asString())));
            } else {
                normalizeInPlace(value);
            }
        }
    }

    private String normalizeFrameFile(String filename) {
        Matcher matcher = FRAME_FILE.matcher(filename);
        if (!matcher.matches()) {
            return filename;
        }
        return "shot-" + label("shot", Long.parseLong(matcher.group(1))) + "." + matcher.group(2);
    }

    /**
     * What an {@code id} property identifies, deduced from the other properties of the same object.
     */
    private static String kindOf(ObjectNode object) {
        if (object.hasNonNull("type")) {
            return object.get("type").asString(); // TreeNode: "movie", "scene" or "shot"
        }
        if (object.has("code") || object.has("sceneId")) {
            return "shot";
        }
        if (object.has("shotCount") || object.has("movieId")) {
            return "scene"; // Scene or SceneSummary
        }
        if (object.has("sceneCount")) {
            return "movie";
        }
        throw new AssertionError("Cannot tell what the id of this object identifies: " + object);
    }

    private static String entityKind(ObjectNode object) {
        String type = object.path("entityType").asString();
        return type.equals("frame") ? "shot" : type;
    }
}
