package com.maniac.mod;

import com.maniac.mod.game.Game;
import com.maniac.mod.net.Net;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;

public class ManiacMod implements ModInitializer {
    @Override
    public void onInitialize() {
        Net.register();
        Game g = Game.INSTANCE;
        ServerLifecycleEvents.SERVER_STARTED.register(g::init);
        ServerLifecycleEvents.SERVER_STARTED.register(s -> g.lobby.boards.refresh());
        ServerLifecycleEvents.SERVER_STOPPING.register(s -> { if (g.running()) g.stop(false); });
        ServerTickEvents.END_SERVER_TICK.register(s -> g.tick());

        UseEntityCallback.EVENT.register((p, w, hand, e, hit) -> {
            if (w.isClient || hit == null || hand != Hand.MAIN_HAND || !(p instanceof ServerPlayerEntity sp)) return ActionResult.PASS;
            ActionResult shop = g.shop.onUse(sp, e);
            if (shop != null) return shop;
            ActionResult board = g.lobby.boards.onUse(sp, e);
            return board != null ? board : g.onUseEntity(sp, e);
        });
        UseBlockCallback.EVENT.register((p, w, hand, hit) ->
                !w.isClient && p instanceof ServerPlayerEntity sp ? g.onUseBlock(sp, hit.getBlockPos()) : ActionResult.PASS);
        UseItemCallback.EVENT.register((p, w, hand) ->
                !w.isClient && p instanceof ServerPlayerEntity sp && g.onUseItem(sp, p.getStackInHand(hand)) ? ActionResult.SUCCESS : ActionResult.PASS);
        AttackEntityCallback.EVENT.register((p, w, hand, e, hit) ->
                !w.isClient && p instanceof ServerPlayerEntity sp && (g.shop.onAttack(sp, e) || g.lobby.boards.onAttack(sp, e) || g.onAttack(sp, e)) ? ActionResult.FAIL : ActionResult.PASS);
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((e, src, amt) ->
                !(e instanceof ServerPlayerEntity sp) || g.allowDamage(sp));
        ServerLivingEntityEvents.ALLOW_DEATH.register((e, src, amt) ->
                !(e instanceof ServerPlayerEntity sp) || g.onDeath(sp));
        ServerPlayConnectionEvents.JOIN.register((h, s, srv) -> g.onJoin(h.player));
        ServerPlayConnectionEvents.DISCONNECT.register((h, srv) -> g.onLeave(h.player));

        ServerPlayNetworking.registerGlobalReceiver(Net.Action.ID, (pl, ctx) -> {
            ServerPlayerEntity p = ctx.player();
            switch (pl.action()) {
                case "cam" -> g.switchCamera(p, pl.arg().equals("prev") ? -1 : 1);
                case "config" -> g.lobby.syncConfig(p);
                default -> {
                    if (!p.hasPermissionLevel(2)) return;
                    switch (pl.action()) {
                        case "set" -> { String[] kv = pl.arg().split("=", 2); if (kv.length == 2) g.cfg.set(kv[0], kv[1]); }
                        case "preset" -> { g.cfg.preset(pl.arg()); g.cfg.save(); }
                        case "start" -> { String err = g.start(); if (err != null) g.notice(p, err, 2); }
                        case "stop" -> g.stop(true);
                        default -> {}
                    }
                    g.lobby.syncConfig(p);
                    g.lobby.boards.refresh();
                }
            }
        });

        CommandRegistrationCallback.EVENT.register((d, reg, env) -> d.register(CommandManager.literal("maniac")
                .requires(s -> s.hasPermissionLevel(2))
                .then(CommandManager.literal("start").executes(c -> {
                    String err = g.start();
                    c.getSource().sendFeedback(() -> Text.literal(err == null ? "Игра началась" : err), false);
                    return 1;
                }))
                .then(CommandManager.literal("stop").executes(c -> { g.stop(true); return 1; }))
                .then(CommandManager.literal("config").executes(c -> {
                    c.getSource().sendFeedback(() -> Text.literal(g.cfg.serialize().replace(";", "\n")), false);
                    return 1;
                }))
                .then(CommandManager.literal("set").then(CommandManager.argument("key", StringArgumentType.word())
                        .then(CommandManager.argument("value", StringArgumentType.word()).executes(c -> {
                            boolean ok = g.cfg.set(StringArgumentType.getString(c, "key"), StringArgumentType.getString(c, "value"));
                            g.lobby.boards.refresh();
                            c.getSource().sendFeedback(() -> Text.literal(ok ? "OK" : "Неизвестный параметр"), false);
                            return ok ? 1 : 0;
                        }))))
                .then(CommandManager.literal("preset").then(CommandManager.argument("name", StringArgumentType.word()).executes(c -> {
                    g.cfg.preset(StringArgumentType.getString(c, "name")); g.cfg.save(); g.lobby.boards.refresh(); return 1;
                })))
                .then(CommandManager.literal("rubilnik").executes(c -> {
                    ServerPlayerEntity p = c.getSource().getPlayerOrThrow();
                    g.placeRubilnik(p.getPos(), p.getYaw());
                    c.getSource().sendFeedback(() -> Text.literal("Рубильник поставлен здесь"), false);
                    return 1;
                }))
                .then(CommandManager.literal("shop").executes(c -> {
                    ServerPlayerEntity p = c.getSource().getPlayerOrThrow();
                    g.shop.place(p.getPos(), p.getYaw());
                    c.getSource().sendFeedback(() -> Text.literal("Магазин поставлен перед вами"), false);
                    return 1;
                }))
                .then(CommandManager.literal("coins").then(CommandManager.argument("player", net.minecraft.command.argument.EntityArgumentType.player())
                        .then(CommandManager.argument("amount", com.mojang.brigadier.arguments.IntegerArgumentType.integer()).executes(c -> {
                            ServerPlayerEntity t = net.minecraft.command.argument.EntityArgumentType.getPlayer(c, "player");
                            int n = com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "amount");
                            var pr = g.shop.wallet.get(t.getUuid());
                            int before = pr.coins;
                            pr.coins = Math.max(0, pr.coins + n);
                            g.shop.wallet.save();
                            g.shop.syncCoins(t, pr.coins - before);
                            c.getSource().sendFeedback(() -> Text.literal(t.getGameProfile().getName() + ": " + pr.coins + " монет"), false);
                            return 1;
                        }))))
                .then(CommandManager.literal("coal").executes(c -> {
                    ServerPlayerEntity p = c.getSource().getPlayerOrThrow();
                    g.placeCoalPile(p.getPos(), p.getYaw());
                    c.getSource().sendFeedback(() -> Text.literal("Куча угля поставлена здесь"), false);
                    return 1;
                }))
                .then(CommandManager.literal("clean").executes(c -> {
                    int n = g.cleanArtifacts();
                    c.getSource().sendFeedback(() -> Text.literal(n < 0 ? "Сначала остановите игру: /maniac stop" : "Удалено сущностей: " + n), false);
                    return n < 0 ? 0 : n;
                }))
                .then(CommandManager.literal("lobby").executes(c -> {
                    ServerPlayerEntity p = c.getSource().getPlayerOrThrow();
                    p.teleport(p.getServerWorld(), -21.5, 8, 13.5, java.util.Set.of(), 0, 0, true);
                    return 1;
                }))));
    }
}
