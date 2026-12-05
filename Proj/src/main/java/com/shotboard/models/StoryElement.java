package com.shotboard.models;

import com.shotboard.visitor.StoryVisitor;

import java.util.List;

/**
 * Composite pattern - Component participant: common interface of every node of the storyboard tree
 * (Movie -> Scene -> Shot), so the tree can be handled uniformly whatever the level.
 * {@link Movie} and {@link Scene} are composites, {@link Shot} is the leaf.
 * <p>
 * Visitor pattern - Element participant: {@link #accept(StoryVisitor)} lets a visitor walk the tree
 * without the entities knowing what the visitor computes.
 */
public interface StoryElement {

    Long getId();

    /**
     * Human readable label of the node, e.g. "Scene 1: Train station (Night)".
     */
    String getLabel();

    /**
     * Direct children of the node, in story order; empty for a leaf.
     */
    List<? extends StoryElement> getChildren();

    /**
     * Visits this element first, then its children in order (pre-order traversal, like {@code Book.accept} in the lab).
     */
    void accept(StoryVisitor visitor);
}
