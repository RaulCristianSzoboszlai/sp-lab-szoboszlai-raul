package com.shotboard.strategy;

import com.shotboard.models.Shot;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Strategy pattern - ConcreteStrategy participant: groups the shots by the time of day of their scene
 * (day and night shots are usually filmed on different shooting days).
 */
@Component
@Order(3)
public class GroupByTimeOfDayStrategy implements ShotGroupingStrategy {

    @Override
    public String name() {
        return "timeOfDay";
    }

    @Override
    public String groupKey(Shot shot) {
        if (shot.getScene() == null || shot.getScene().getTimeOfDay() == null) {
            return UNSPECIFIED;
        }
        return shot.getScene().getTimeOfDay().getLabel();
    }
}
