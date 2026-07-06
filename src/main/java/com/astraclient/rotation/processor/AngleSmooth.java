package com.astraclient.rotation.processor;

import com.astraclient.module.impl.combat.Rotation;
import com.astraclient.rotation.RotationProcessor;

public interface AngleSmooth extends RotationProcessor {
    Rotation smooth(Rotation from, Rotation target, float hSpeed, float vSpeed);
    int calculateTicks(Rotation from, Rotation target);

    @Override
    default Rotation process(Rotation from, Rotation target, boolean isFinal) {
        return smooth(from, target, 0, 0);
    }
}
