package com.astraclient.rotation;

import com.astraclient.module.impl.combat.Rotation;

public interface RotationProcessor {
    Rotation process(Rotation from, Rotation target, boolean isFinal);
    boolean running();
}
