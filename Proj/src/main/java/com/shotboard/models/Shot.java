package com.shotboard.models;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.shotboard.visitor.StoryVisitor;

import java.util.List;

/**
 * One recording from a single camera position; child of a {@link Scene} (leaf of the tree).
 * <p>
 * Composite pattern - Leaf participant: it has no children.
 * Visitor pattern - ConcreteElement participant.
 * <p>
 * A plain object, independent of the database: the persistence adapters store it as a {@code ShotDocument}.
 */
public class Shot implements StoryElement {

    private Long id;

    // position of the shot in its scene (Shot 1.1, 1.2, ...); unique per scene
    private Integer number;

    private String description;

    private String dialogue;

    // only the filename of the storyboard frame (e.g. "shot-12.png"); the image itself is in GridFS; null = no frame
    @JsonProperty(access = JsonProperty.Access.READ_ONLY) // set only by the upload endpoint
    private String frameImage;

    private CameraAngle cameraAngle;

    private Integer durationSeconds;

    private String location;

    @JsonIgnore // back-reference: the JSON exposes only sceneId, avoiding Scene <-> Shot recursion
    private Scene scene;

    public Shot() {
    }

    public Shot(Integer number, String description, CameraAngle cameraAngle, Integer durationSeconds, String location) {
        this.number = number;
        this.description = description;
        this.cameraAngle = cameraAngle;
        this.durationSeconds = durationSeconds;
        this.location = location;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Integer getNumber() {
        return number;
    }

    public void setNumber(Integer number) {
        this.number = number;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getDialogue() {
        return dialogue;
    }

    public void setDialogue(String dialogue) {
        this.dialogue = dialogue;
    }

    public String getFrameImage() {
        return frameImage;
    }

    public void setFrameImage(String frameImage) {
        this.frameImage = frameImage;
    }

    public CameraAngle getCameraAngle() {
        return cameraAngle;
    }

    public void setCameraAngle(CameraAngle cameraAngle) {
        this.cameraAngle = cameraAngle;
    }

    public Integer getDurationSeconds() {
        return durationSeconds;
    }

    public void setDurationSeconds(Integer durationSeconds) {
        this.durationSeconds = durationSeconds;
    }

    public String getLocation() {
        return location;
    }

    public void setLocation(String location) {
        this.location = location;
    }

    public Scene getScene() {
        return scene;
    }

    public void setScene(Scene scene) {
        this.scene = scene;
    }

    @JsonProperty(value = "sceneId", access = JsonProperty.Access.READ_ONLY)
    public Long getSceneId() {
        return scene == null ? null : scene.getId();
    }

    /**
     * Storyboard code of the shot: "sceneNumber.shotNumber" (e.g. "1.2").
     */
    @JsonProperty(value = "code", access = JsonProperty.Access.READ_ONLY)
    public String getCode() {
        if (scene == null) {
            return String.valueOf(number);
        }
        return scene.getNumber() + "." + number;
    }

    @JsonProperty(value = "hasFrame", access = JsonProperty.Access.READ_ONLY)
    public boolean hasFrame() {
        return frameImage != null;
    }

    /**
     * URL the UI uses to display the frame: {@code <img src="/api/shots/12/frame">}; null when there is no frame.
     */
    @JsonProperty(value = "frameUrl", access = JsonProperty.Access.READ_ONLY)
    public String getFrameUrl() {
        return frameImage == null || id == null ? null : "/api/shots/" + id + "/frame";
    }

    /**
     * Label in the tree, e.g. "Shot 1.2: Close-up on character's face".
     */
    @Override
    @JsonIgnore
    public String getLabel() {
        return "Shot " + getCode() + ": " + description;
    }

    @Override
    @JsonIgnore
    public List<StoryElement> getChildren() {
        return List.of();
    }

    @Override
    public void accept(StoryVisitor visitor) {
        visitor.visit(this);
    }
}
