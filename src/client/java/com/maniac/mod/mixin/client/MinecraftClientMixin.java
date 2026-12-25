package com.maniac.mod.mixin.client;

import com.maniac.mod.client.HudState;
import com.maniac.mod.client.MenuModes;
import com.maniac.mod.client.PlayerInventoryScreen;
import com.maniac.mod.client.ConfigScreen;
import com.maniac.mod.client.FactoryTerminalScreen;
import com.maniac.mod.client.StatsScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The inventory and every vanilla container screen stay closed on a Maniac server; the mod's own screens are not container screens. */
@Mixin(MinecraftClient.class)
public abstract class MinecraftClientMixin {
    @Inject(method = "setScreen", at = @At("HEAD"), cancellable = true)
    private void maniac$noContainers(Screen screen, CallbackInfo ci) {
        if (!MenuModes.allowed() && (screen instanceof PlayerInventoryScreen || screen instanceof ConfigScreen
                || screen instanceof FactoryTerminalScreen || screen instanceof StatsScreen)) {
            ci.cancel();
            return;
        }
        if (!MenuModes.allowed()) return;
        if (screen instanceof InventoryScreen) {
            ci.cancel();
            MinecraftClient.getInstance().setScreen(new PlayerInventoryScreen());
        } else if (screen instanceof HandledScreen<?> && HudState.inMatch()) ci.cancel();
    }

    @Inject(method = "handleInputEvents", at = @At("HEAD"))
    private void maniac$spectatorInventory(CallbackInfo ci) {
        var client = MinecraftClient.getInstance();
        if (MenuModes.allowed() && client.player != null && client.player.isSpectator()
                && client.options.inventoryKey.wasPressed()) {
            client.setScreen(new PlayerInventoryScreen());
        }
    }
}
