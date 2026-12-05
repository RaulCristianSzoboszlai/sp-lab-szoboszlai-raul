package com.shotboard.observer;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Observer pattern - ConcreteSubject participant: its state is the last change made to the storyboard;
 * every create / update / delete / frame upload done through the REST API changes it and all the attached
 * observers are notified (push model: the change itself is sent to them).
 * <p>
 * Singleton Spring bean, shared by the controllers that change the storyboard and by the
 * {@code EventsController} that attaches one observer per connected browser.
 */
@Component
public class StoryboardChangeSubject implements Subject {

    // thread-safe: observers are attached / detached / notified from different HTTP request threads
    private final List<Observer> observers = new CopyOnWriteArrayList<>();
    private volatile StoryboardChange lastChange;

    @Override
    public void attach(Observer observer) {
        observers.add(observer);
    }

    @Override
    public void detach(Observer observer) {
        observers.remove(observer);
    }

    @Override
    public void notifyObservers(StoryboardChange change) {
        for (Observer observer : observers) {
            observer.update(change);
        }
    }

    /**
     * Changes the state of the subject and notifies all the observers.
     */
    public void changed(Long movieId, String entityType, String action, Long entityId) {
        StoryboardChange change = new StoryboardChange(movieId, entityType, action, entityId);
        lastChange = change;
        notifyObservers(change);
    }

    public StoryboardChange getLastChange() {
        return lastChange;
    }

    public int getObserversCount() {
        return observers.size();
    }
}
