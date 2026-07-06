package com.astraclient.rotation;

import com.astraclient.module.impl.combat.Rotation;
import net.minecraft.entity.Entity;

import java.util.List;

public record RotationTarget(
    Rotation rotation,
    Entity entity,
    List<RotationProcessor> processors,
    int ticksUntilReset,
    float resetThreshold,
    boolean considerInventory,
    RotationMode movementCorrection
) {
    public Rotation towards(Rotation from, boolean isFinal) {
        Rotation result = rotation;
        for (RotationProcessor p : processors) {
            result = p.process(from, result, isFinal);
        }
        return result;
    }
}
