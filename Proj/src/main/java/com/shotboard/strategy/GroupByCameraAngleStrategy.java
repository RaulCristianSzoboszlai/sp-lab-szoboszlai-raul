package com.shotboard.strategy;

import com.shotboard.models.Shot;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Strategy pattern - ConcreteStrategy participant: groups the shots by camera angle,
 * using the display label ("Close-up", "Over-the-shoulder", ...).
 */
@Component
@Order(2)
public class GroupByCameraAngleStrategy implements ShotGroupingStrategy {

    @Override
    public String name() {
        return "cameraAngle";
    }

    @Override
    public String groupKey(Shot shot) {
        return shot.getCameraAngle() == null ? UNSPECIFIED : shot.getCameraAngle().getLabel();
    }
}
