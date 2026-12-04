package com.shotboard.commands;

/**
 * Command pattern - Command participant: encapsulates a request (an operation on the storyboard) as an object.
 * Controllers (Invoker / Client) build a concrete command and call {@link #execute()}.
 */
public interface Command<T> {
    T execute();
}
