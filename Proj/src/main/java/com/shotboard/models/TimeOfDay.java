package com.shotboard.models;

/**
 * When a scene takes place in the story (useful for planning day / night shooting).
 */
public enum TimeOfDay {
    DAY("Day"),
    NIGHT("Night");

    private final String label;

    TimeOfDay(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
