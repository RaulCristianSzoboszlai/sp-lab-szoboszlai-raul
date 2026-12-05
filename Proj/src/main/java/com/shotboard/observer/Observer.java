package com.shotboard.observer;

/**
 * Observer pattern - Observer participant: gets notified by a {@link Subject} when the storyboard changes.
 */
public interface Observer {
    void update(StoryboardChange change);
}
