package com.shotboard.observer;

/**
 * Observer pattern - Subject participant: keeps a collection of observers
 * and notifies them whenever its state changes.
 */
public interface Subject {
    void attach(Observer observer);

    void detach(Observer observer);

    void notifyObservers(StoryboardChange change);
}
