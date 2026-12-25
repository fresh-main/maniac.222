package com.maniac.mod.mixin.client;

import net.minecraft.entity.decoration.DisplayEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Limits distant block displays on the client. Set -Dmaniac.blockDisplayDistance=0 to disable. */
@Mixin(DisplayEntity.class)
public abstract class BlockDisplayDistanceMixin {
    @Unique private static final double maniac$distanceSquared = maniac$distanceSquared();

    @Unique private static double maniac$distanceSquared() {
        try {
            int distance = Integer.parseInt(System.getProperty("maniac.blockDisplayDistance", "48"));
            if (distance == 0) return Double.POSITIVE_INFINITY;
            distance = Math.max(16, Math.min(256, distance));
            return (double) distance * distance;
        } catch (NumberFormatException ignored) { return 48 * 48; }
    }

    @Inject(method = "shouldRender(D)Z", at = @At("HEAD"), cancellable = true)
    private void maniac$limitBlockDisplays(double distance, CallbackInfoReturnable<Boolean> cir) {
        Object self = this;
        if (distance > maniac$distanceSquared && self instanceof DisplayEntity.BlockDisplayEntity display
                && !display.isGlowing() && display.getViewRange() <= 1.5f) cir.setReturnValue(false);
    }
}
