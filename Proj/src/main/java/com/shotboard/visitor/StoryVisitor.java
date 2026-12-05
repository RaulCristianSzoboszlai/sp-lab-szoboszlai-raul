package com.shotboard.visitor;

import com.shotboard.models.Movie;
import com.shotboard.models.Scene;
import com.shotboard.models.Shot;

/**
 * Visitor pattern - Visitor participant: declares one visit operation per concrete element of the
 * storyboard tree. New operations on the tree (building the tree view, computing the summary, ...)
 * are added as new visitors, without changing the entities.
 * <p>
 * The elements call the visit operations in pre-order: a movie, then each of its scenes followed by
 * that scene's shots.
 */
public interface StoryVisitor {

    void visit(Movie movie);

    void visit(Scene scene);

    void visit(Shot shot);
}
