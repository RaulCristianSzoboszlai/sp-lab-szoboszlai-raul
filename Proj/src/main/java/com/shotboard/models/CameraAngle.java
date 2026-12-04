package com.shotboard.models;

/**
 * Framing / camera position of a shot.
 */
public enum CameraAngle {
    WIDE("Wide"),
    MEDIUM("Medium"),
    CLOSE_UP("Close-up"),
    EXTREME_CLOSE_UP("Extreme close-up"),
    OVER_THE_SHOULDER("Over-the-shoulder"),
    POINT_OF_VIEW("Point of view"),
    LOW_ANGLE("Low angle"),
    HIGH_ANGLE("High angle"),
    AERIAL("Aerial");

    private final String label;

    CameraAngle(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
