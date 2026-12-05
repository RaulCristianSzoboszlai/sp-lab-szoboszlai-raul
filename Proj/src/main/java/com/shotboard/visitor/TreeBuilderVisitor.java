package com.shotboard.visitor;

import com.shotboard.dto.TreeNode;
import com.shotboard.models.CameraAngle;
import com.shotboard.models.Movie;
import com.shotboard.models.Scene;
import com.shotboard.models.Shot;
import com.shotboard.models.TimeOfDay;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Visitor pattern - ConcreteVisitor participant: builds the {@link TreeNode} structure of a movie
 * while traversing the Movie -> Scene -> Shot composite.
 * <p>
 * The traversal is pre-order, so every scene arrives right after the movie and every shot right after
 * its scene: the visitor only has to remember the movie node and the scene currently being visited.
 * A new instance must be used for every movie.
 */
public class TreeBuilderVisitor implements StoryVisitor {

    private TreeNode root;
    private TreeNode currentScene;

    @Override
    public void visit(Movie movie) {
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("title", movie.getTitle());
        details.put("genre", movie.getGenre());
        details.put("director", movie.getDirector());
        details.put("description", movie.getDescription());
        details.put("sceneCount", movie.getSceneCount());
        root = node("movie", movie.getId(), movie.getLabel(), details);
        currentScene = null;
    }

    @Override
    public void visit(Scene scene) {
        if (root == null) {
            throw new IllegalStateException("Scene " + scene.getId() + " visited before its movie");
        }
        TimeOfDay timeOfDay = scene.getTimeOfDay();
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("number", scene.getNumber());
        details.put("title", scene.getTitle());
        details.put("description", scene.getDescription());
        details.put("timeOfDay", timeOfDay);
        details.put("timeOfDayLabel", timeOfDay == null ? null : timeOfDay.getLabel());
        details.put("shotCount", scene.getShotCount());
        currentScene = node("scene", scene.getId(), scene.getLabel(), details);
        root.children().add(currentScene);
    }

    @Override
    public void visit(Shot shot) {
        if (currentScene == null) {
            throw new IllegalStateException("Shot " + shot.getId() + " visited before its scene");
        }
        CameraAngle angle = shot.getCameraAngle();
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("number", shot.getNumber());
        details.put("code", shot.getCode());
        details.put("description", shot.getDescription());
        details.put("cameraAngle", angle);
        details.put("cameraAngleLabel", angle == null ? null : angle.getLabel());
        details.put("durationSeconds", shot.getDurationSeconds());
        details.put("location", shot.getLocation());
        details.put("dialogue", shot.getDialogue());
        details.put("hasFrame", shot.hasFrame());
        details.put("frameUrl", shot.getFrameUrl());
        currentScene.children().add(node("shot", shot.getId(), shot.getLabel(), details));
    }

    /**
     * The tree of the visited movie; null if no movie was visited.
     */
    public TreeNode getTree() {
        return root;
    }

    private static TreeNode node(String type, Long id, String label, Map<String, Object> details) {
        return new TreeNode(type, id, label, details, new ArrayList<>());
    }
}
