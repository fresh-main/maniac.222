package com.maniac.mod.client;

import com.maniac.mod.game.Crawl;
import com.maniac.mod.net.Net;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.block.DoorBlock;
import net.minecraft.util.ActionResult;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

public class ManiacClient implements ClientModInitializer {
    static KeyBinding camPrev, camNext, settings, crawl;
    static boolean crawling;
    static boolean forkCharging;

    @Override
    public void onInitializeClient() {
        String cat = "key.categories.maniac";
        camPrev = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.maniac.cam_prev", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_LEFT_BRACKET, cat));
        camNext = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.maniac.cam_next", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_BRACKET, cat));
        settings = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.maniac.settings", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_F7, cat));
        crawl = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.maniac.crawl", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_C, cat));

        ClientPlayNetworking.registerGlobalReceiver(Net.Hud.ID, (p, ctx) -> HudState.onHud(p));
        ClientPlayNetworking.registerGlobalReceiver(Net.LobbyInfo.ID, (p, ctx) -> { HudState.lobby = p; HudState.lobbyAt = System.currentTimeMillis(); });
        ClientPlayNetworking.registerGlobalReceiver(Net.Notice.ID, (p, ctx) -> Toasts.push(p.text(), p.style()));
        ClientPlayNetworking.registerGlobalReceiver(Net.Coins.ID, (p, ctx) -> {
            if (HudState.coins < 0) HudState.shownCoins = p.coins();
            HudState.coins = p.coins();
            if (p.delta() != 0) { HudState.coinDelta = p.delta(); HudState.coinDeltaAt = System.currentTimeMillis(); }
        });
        ClientPlayNetworking.registerGlobalReceiver(Net.ConfigSync.ID, (p, ctx) -> ConfigScreen.receive(p.data(), p.canEdit()));
        ClientPlayNetworking.registerGlobalReceiver(Net.FactoryTerminal.ID, (p, ctx) -> {
            var mc = net.minecraft.client.MinecraftClient.getInstance();
            mc.execute(() -> { if (p.open()) mc.setScreen(new FactoryTerminalScreen()); });
        });
        ClientPlayNetworking.registerGlobalReceiver(Net.ElevatorStep.ID, (step, ctx) -> {
            var mc = net.minecraft.client.MinecraftClient.getInstance();
            mc.execute(() -> {
                if (mc.player == null) return;
                var p = mc.player;
                p.setPosition(p.getX(), p.getY() + step.dy(), p.getZ());
                p.setVelocity(p.getVelocity().x, 0, p.getVelocity().z);
                p.fallDistance = 0;
            });
        });
        ClientPlayNetworking.registerGlobalReceiver(Net.Stats.ID,(p,ctx)->net.minecraft.client.MinecraftClient.getInstance().execute(()->net.minecraft.client.MinecraftClient.getInstance().setScreen(new StatsScreen(p))));

        // CrawlSync — из HEAD
        ClientPlayNetworking.registerGlobalReceiver(Net.CrawlSync.ID, (p, ctx) -> {
            if (p.crawling()) Crawl.CLIENT.add(p.player());
            else Crawl.CLIENT.remove(p.player());
        });

        // DISCONNECT — объединяем обе версии
        ClientPlayConnectionEvents.DISCONNECT.register((h, c) -> {
            HudState.reset();
            Crawl.CLIENT.clear();
            crawling = false;
            forkCharging = false;
        });

        HudRenderCallback.EVENT.register(HudRenderer::render);

        UseBlockCallback.EVENT.register((p, w, hand, hit) ->
                w.isClient && HudState.inMatch() && w.getBlockState(hit.getBlockPos()).getBlock() instanceof DoorBlock ? ActionResult.SUCCESS : ActionResult.PASS);
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (mc.player == null) return;
            boolean forkHeld = com.maniac.mod.game.Items.mid(mc.player.getMainHandStack()).equals("factory_fork");
            boolean charge = HudState.inMatch() && mc.currentScreen == null && forkHeld && mc.options.useKey.isPressed();
            if (charge != forkCharging) {
                if (charge) send("factory_fork_charge", "");
                else if (forkHeld && mc.currentScreen == null) send("factory_fork_release", "");
                forkCharging = charge;
            }
            if(mc.currentScreen instanceof StatsScreen stats&&stats.shouldCloseForNextRound())mc.setScreen(null);
            if (mc.currentScreen instanceof FactoryTerminalScreen && !HudState.inMatch()) mc.setScreen(null);
            boolean wantCrawl = mc.currentScreen == null && crawl.isPressed();
            if (wantCrawl != crawling) {
                crawling = wantCrawl;
                if (wantCrawl) Crawl.CLIENT.add(mc.player.getUuid());
                else Crawl.CLIENT.remove(mc.player.getUuid());
                if (ClientPlayNetworking.canSend(Net.CrawlKey.ID)) ClientPlayNetworking.send(new Net.CrawlKey(wantCrawl));
            }
            while (camPrev.wasPressed()) send("cam", "prev");
            while (camNext.wasPressed()) send("cam", "next");
            while (settings.wasPressed()) { send("config", ""); mc.setScreen(new ConfigScreen()); }
            if (HudState.inMatch() && HudState.flag(1)) mc.player.setSprinting(false);
        });
    }

    public static void send(String action, String arg) {
        if (ClientPlayNetworking.canSend(Net.Action.ID)) ClientPlayNetworking.send(new Net.Action(action, arg));
    }
}
