package com.shotboard.strategy;

import com.shotboard.models.Shot;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Strategy pattern - ConcreteStrategy participant: groups the shots by location
 * (useful for planning the shooting days: every location is visited once).
 */
@Component
@Order(1)
public class GroupByLocationStrategy implements ShotGroupingStrategy {

    @Override
    public String name() {
        return "location";
    }

    @Override
    public String groupKey(Shot shot) {
        return ShotGroupingStrategy.keyOrUnspecified(shot.getLocation());
    }
}
