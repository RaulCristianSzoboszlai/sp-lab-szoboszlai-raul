package com.shotboard.persistence.mongo;

import com.shotboard.models.CameraAngle;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * How a {@link com.shotboard.models.Shot} is stored in MongoDB: one document in the {@code shots} collection,
 * linked to its scene by {@code sceneId}. The unique index {@code {sceneId, number}} keeps the shot numbers
 * unique inside a scene.
 */
@Document(collection = ShotDocument.COLLECTION)
@CompoundIndex(name = "scene_number", def = "{'sceneId': 1, 'number': 1}", unique = true)
public class ShotDocument {

    public static final String COLLECTION = "shots";

    @Id
    private Long id;

    private Long sceneId;

    private Integer number;

    private String description;

    private String dialogue;

    // only the filename of the storyboard frame (e.g. "shot-12.png"); null = no frame
    private String frameImage;

    private CameraAngle cameraAngle;

    private Integer durationSeconds;

    private String location;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getSceneId() {
        return sceneId;
    }

    public void setSceneId(Long sceneId) {
        this.sceneId = sceneId;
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
}
