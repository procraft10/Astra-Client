package com.astraclient.mixin;

import com.astraclient.module.impl.movement.FreecamModule;
import com.astraclient.module.impl.movement.FreelookModule;
import net.minecraft.client.render.Camera;
import net.minecraft.util.math.MathHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
public class CameraMixin {
    @Inject(method = "update", at = @At("TAIL"))
    private void onUpdate(CallbackInfo ci) {
        Camera self = (Camera)(Object)this;

        FreecamModule freecam = FreecamModule.getInstance();
        if (freecam != null && freecam.enabled()) {
            self.setRotation(freecam.getYaw(), freecam.getPitch());
            self.setPos(freecam.getX(), freecam.getY(), freecam.getZ());
            return;
        }

        FreelookModule freelook = FreelookModule.getInstance();
        if (freelook == null) return;

        if (freelook.isSnapping()) {
            float t = freelook.updateSnap();
            if (t >= 0f) {
                float yaw = freelook.getSnapStartYaw() + MathHelper.wrapDegrees(freelook.getBodyYaw() - freelook.getSnapStartYaw()) * t;
                float pitch = freelook.getSnapStartPitch() + (freelook.getBodyPitch() - freelook.getSnapStartPitch()) * t;
                self.setRotation(yaw, pitch);
            }
        } else if (freelook.isActive()) {
            self.setRotation(freelook.getFreelookYaw(), freelook.getFreelookPitch());
        }
    }
}
