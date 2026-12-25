package com.maniac.mod;

import com.maniac.mod.game.Crawl;
import com.maniac.mod.game.Game;
import com.maniac.mod.game.CopperLights;
import com.maniac.mod.net.Net;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.arguments.DoubleArgumentType;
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
    private static int setPhoneWall(Game game, net.minecraft.server.command.ServerCommandSource source,
                                    String id, double distance)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        String error = game.phoneSpawns.setWall(id, source.getPlayerOrThrow(), distance);
        source.sendFeedback(() -> Text.literal(error == null
                ? "Точка «" + id + "» сохранена. Проверьте её через /maniac phone_spawn move " + id
                : error), false);
        return error == null ? 1 : 0;
    }

    private static int addVent(Game game, net.minecraft.server.command.ServerCommandSource source, String id, boolean locked)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayerEntity player = source.getPlayerOrThrow();
        boolean ok = game.vents.add(id, player.getPos(), player.getYaw(), locked);
        source.sendFeedback(() -> Text.literal(ok
                ? "Вентиляция «" + id + "» добавлена" + (locked ? " (только вход)" : "")
                : "Такой id уже есть"), false);
        return ok ? 1 : 0;
    }

    @Override
    public void onInitialize() {
        com.maniac.mod.block.ModBlocks.register();
        Net.register();
        CopperLights.register();
        Game g = Game.INSTANCE;
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents.ENTITY_LOAD.register((e, w) -> g.lobby.boards.onEntityLoad(e));
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents.ENTITY_UNLOAD.register((e, w) -> g.lobby.boards.onEntityUnload(e));
        ServerLifecycleEvents.SERVER_STARTED.register(g::init);
        ServerLifecycleEvents.SERVER_STARTED.register(s -> g.lobby.boards.refresh());
        ServerLifecycleEvents.SERVER_STOPPING.register(s -> { g.phoneSpawns.cancel(); if (g.running()) g.stop(false); });
        ServerTickEvents.END_SERVER_TICK.register(s -> g.tick());

        UseEntityCallback.EVENT.register((p, w, hand, e, hit) -> {
            if (w.isClient || hit == null || hand != Hand.MAIN_HAND || !(p instanceof ServerPlayerEntity sp)) return ActionResult.PASS;
            ActionResult shop = g.shop.onUse(sp, e);
            if (shop != null) return shop;
            ActionResult board = g.lobby.boards.onUse(sp, e);
            if (board != null) return board;
            ActionResult vent = g.vents.onUse(sp, e);
            if (vent != null) return vent;
            ActionResult lever = g.levers.onUse(sp, e);
            return lever != null ? lever : g.onUseEntity(sp, e);
        });
        UseBlockCallback.EVENT.register((p, w, hand, hit) ->
                !w.isClient && hand == Hand.MAIN_HAND && p instanceof ServerPlayerEntity sp ? g.onUseBlock(sp, hit.getBlockPos()) : ActionResult.PASS);
        UseItemCallback.EVENT.register((p, w, hand) ->
                !w.isClient && p instanceof ServerPlayerEntity sp && g.onUseItem(sp, p.getStackInHand(hand)) ? ActionResult.SUCCESS : ActionResult.PASS);
        AttackEntityCallback.EVENT.register((p, w, hand, e, hit) ->
                !w.isClient && p instanceof ServerPlayerEntity sp && (g.shop.onAttack(sp, e) || g.lobby.boards.onAttack(sp, e) || g.onAttack(sp, e)) ? ActionResult.FAIL : ActionResult.PASS);
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((e, src, amt) ->
                !(e instanceof ServerPlayerEntity sp) || g.allowDamage(sp));
        ServerLivingEntityEvents.ALLOW_DEATH.register((e, src, amt) ->
                !(e instanceof ServerPlayerEntity sp) || g.onDeath(sp));
        ServerPlayConnectionEvents.JOIN.register((h, s, srv) -> { g.onJoin(h.player); Crawl.sendAll(h.player); });
        ServerPlayConnectionEvents.DISCONNECT.register((h, srv) -> g.onLeave(h.player));

        ServerPlayNetworking.registerGlobalReceiver(Net.CrawlKey.ID, (pl, ctx) -> {
            ServerPlayerEntity p = ctx.player();
            Crawl.set(p.server, p.getUuid(), "key", pl.down() && g.canCrawl(p));
            Crawl.echo(p);
        });
        ServerPlayNetworking.registerGlobalReceiver(Net.Action.ID, (pl, ctx) -> {
            ServerPlayerEntity p = ctx.player();
            switch (pl.action()) {
                case "cam" -> g.switchCamera(p, pl.arg().equals("prev") ? -1 : 1);
                case "config" -> g.lobby.syncConfig(p);
                case "factory_code" -> g.submitFactoryCode(p, pl.arg());
                case "factory_fork_charge" -> g.factoryForkAction(p, true);
                case "factory_fork_release" -> g.factoryForkAction(p, false);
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
                .then(CommandManager.literal("camera_add")
                        .then(CommandManager.argument("location", StringArgumentType.word())
                                .then(CommandManager.argument("number", com.mojang.brigadier.arguments.IntegerArgumentType.integer(0, 999))
                                        .executes(c -> {
                                            String location = StringArgumentType.getString(c, "location");
                                            int number = com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "number");
                                            boolean ok = g.cameraSpawns.add(c.getSource().getPlayerOrThrow(), location, number);
                                            c.getSource().sendFeedback(() -> Text.literal(ok
                                                    ? "Камера " + location + ":" + number + " сохранена."
                                                    : "Остановите игру, проверьте мир и локацию camp или christmas_factory."), false);
                                            return ok ? 1 : 0;
                                        }))))
                .then(CommandManager.literal("camera_remove")
                        .then(CommandManager.argument("location", StringArgumentType.word())
                                .then(CommandManager.argument("number", com.mojang.brigadier.arguments.IntegerArgumentType.integer(0, 999))
                                        .executes(c -> {
                                            boolean ok = g.cameraSpawns.remove(StringArgumentType.getString(c, "location"),
                                                    com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "number"));
                                            c.getSource().sendFeedback(() -> Text.literal(ok ? "Камера удалена." : "Камера не найдена или игра идёт."), false);
                                            return ok ? 1 : 0;
                                        }))))
                .then(CommandManager.literal("camera_list").executes(c -> {
                    var entries = g.cfg.cameraSpawns;
                    c.getSource().sendFeedback(() -> Text.literal(entries == null || entries.isEmpty()
                            ? "Камеры не настроены." : String.join(", ", entries.keySet())), false);
                    return 1;
                }))
                .then(CommandManager.literal("start").executes(c -> {
                    String err = g.start();
                    c.getSource().sendFeedback(() -> Text.literal(err == null ? "Игра началась" : err), false);
                    return 1;
                }))
                .then(CommandManager.literal("stop").executes(c -> { g.stop(true); return 1; }))
                .then(CommandManager.literal("phone_spawn")
                        .then(CommandManager.literal("wall").then(CommandManager.argument("id", StringArgumentType.word())
                                .executes(c -> setPhoneWall(g, c.getSource(), StringArgumentType.getString(c, "id"), 0.125))
                                .then(CommandManager.argument("distance", DoubleArgumentType.doubleArg(-1, 1))
                                        .executes(c -> setPhoneWall(g, c.getSource(), StringArgumentType.getString(c, "id"),
                                                DoubleArgumentType.getDouble(c, "distance"))))))
                        .then(CommandManager.literal("bind").executes(c -> {
                            boolean ok = g.phoneSpawns.bind(c.getSource().getPlayerOrThrow());
                            c.getSource().sendFeedback(() -> Text.literal(ok ? "Телефон привязан." : "Остановите игру и подойдите к дисплею телефона ближе 8 блоков."), false);
                            return ok ? 1 : 0;
                        }))
                        .then(CommandManager.literal("add").then(CommandManager.argument("id", StringArgumentType.word()).executes(c -> {
                            ServerPlayerEntity p = c.getSource().getPlayerOrThrow();
                            String id = StringArgumentType.getString(c, "id");
                            boolean ok = p.getWorld() == g.world() && g.phoneSpawns.add(id, p);
                            c.getSource().sendFeedback(() -> Text.literal(ok ? "Точка телефона сохранена для текущей локации." : "Игра идёт, ID занят или вы не в основном мире."), false);
                            return ok ? 1 : 0;
                        })))
                        .then(CommandManager.literal("remove").then(CommandManager.argument("id", StringArgumentType.word()).executes(c -> {
                            boolean ok = g.phoneSpawns.remove(StringArgumentType.getString(c, "id"));
                            c.getSource().sendFeedback(() -> Text.literal(ok ? "Точка удалена." : "Точка не найдена или игра идёт."), false);
                            return ok ? 1 : 0;
                        })))
                        .then(CommandManager.literal("list").executes(c -> {
                            String ids = String.join(", ", g.phoneSpawns.variants().keySet());
                            c.getSource().sendFeedback(() -> Text.literal(ids.isEmpty() ? "Точек для этой локации нет." : ids), false);
                            return 1;
                        }))
                        .then(CommandManager.literal("move").then(CommandManager.argument("id", StringArgumentType.word()).executes(c -> {
                            boolean ok = g.phoneSpawns.preview(StringArgumentType.getString(c, "id"));
                            c.getSource().sendFeedback(() -> Text.literal(ok ? "Перенос телефона запрошен." : "Точка не найдена, перенос уже идёт или игра запущена."), false);
                            return ok ? 1 : 0;
                        }))))
                .then(CommandManager.literal("blower_add").then(CommandManager.argument("id", StringArgumentType.word()).executes(c -> {
                    ServerPlayerEntity p = c.getSource().getPlayerOrThrow();
                    String id = StringArgumentType.getString(c, "id");
                    if (g.cfg.factoryBlowers == null) g.cfg.factoryBlowers = new java.util.LinkedHashMap<>();
                    if (id.equals("default") || g.cfg.factoryBlowers.containsKey(id)) {
                        c.getSource().sendFeedback(() -> Text.literal("Такой ID уже занят. Выберите другой."), false);
                        return 0;
                    }
                    g.cfg.factoryBlowers.put(id, String.format(java.util.Locale.ROOT, "%.3f,%.3f,%.3f,%.2f,%.2f",
                            p.getX(), p.getY(), p.getZ(), p.getYaw(), p.getPitch()));
                    g.cfg.save();
                    c.getSource().sendFeedback(() -> Text.literal("Поток «" + id + "» сохранён для следующего раунда."), false);
                    return 1;
                })))
                .then(CommandManager.literal("blower_remove").then(CommandManager.argument("id", StringArgumentType.word()).executes(c -> {
                    String id = StringArgumentType.getString(c, "id");
                    boolean removed;
                    if (id.equals("default")) { removed = !g.cfg.factoryBlower.isEmpty(); g.cfg.factoryBlower = ""; }
                    else removed = g.cfg.factoryBlowers != null && g.cfg.factoryBlowers.remove(id) != null;
                    if (removed) g.cfg.save();
                    c.getSource().sendFeedback(() -> Text.literal(removed ? "Поток удалён." : "Поток не найден."), false);
                    return removed ? 1 : 0;
                })))
                .then(CommandManager.literal("blower_list").executes(c -> {
                    var ids = new java.util.ArrayList<String>();
                    if (!g.cfg.factoryBlower.isEmpty()) ids.add("default");
                    if (g.cfg.factoryBlowers != null) ids.addAll(g.cfg.factoryBlowers.keySet());
                    c.getSource().sendFeedback(() -> Text.literal(ids.isEmpty() ? "Потоков нет." : String.join(", ", ids)), false);
                    return ids.size();
                }))
                .then(CommandManager.literal("elevator_panel").then(CommandManager.argument("cabin_floor", com.mojang.brigadier.arguments.IntegerArgumentType.integer(0, 4)).executes(c -> {
                    ServerPlayerEntity p = c.getSource().getPlayerOrThrow();
                    int cabin = com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "cabin_floor");
                    double y = p.getY() + 1.25 - com.maniac.mod.location.christmas_factory.FactoryElevator.floorHeight(cabin)
                            + com.maniac.mod.location.christmas_factory.FactoryElevator.floorHeight(0);
                    g.cfg.factoryElevatorPanel = String.format(java.util.Locale.ROOT, "%.3f,%.3f,%.3f,%.2f",
                            p.getX(), y, p.getZ(), p.getYaw());
                    g.cfg.save();
                    c.getSource().sendFeedback(() -> Text.literal("Панель лифта сохранена для следующего раунда."), false);
                    return 1;
                })))
                .then(CommandManager.literal("elevator_panel_clear").executes(c -> {
                    boolean removed = g.cfg.factoryElevatorPanel != null && !g.cfg.factoryElevatorPanel.isBlank();
                    g.cfg.factoryElevatorPanel = "";
                    if (removed) g.cfg.save();
                    c.getSource().sendFeedback(() -> Text.literal(removed ? "Настройка панели удалена." : "Панель не настроена."), false);
                    return removed ? 1 : 0;
                }))
                .then(CommandManager.literal("elevator_button").then(CommandManager.argument("floor", com.mojang.brigadier.arguments.IntegerArgumentType.integer(0, 4))
                        .then(CommandManager.argument("cabin_floor", com.mojang.brigadier.arguments.IntegerArgumentType.integer(0, 4)).executes(c -> {
                            ServerPlayerEntity p = c.getSource().getPlayerOrThrow();
                            int floor = com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "floor");
                            int cabin = com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "cabin_floor");
                            double y = p.getY() - com.maniac.mod.location.christmas_factory.FactoryElevator.floorHeight(cabin)
                                    + com.maniac.mod.location.christmas_factory.FactoryElevator.floorHeight(0);
                            if (g.cfg.factoryElevatorButtons == null) g.cfg.factoryElevatorButtons = new java.util.LinkedHashMap<>();
                            g.cfg.factoryElevatorButtons.put(Integer.toString(floor), String.format(java.util.Locale.ROOT, "%.3f,%.3f,%.3f,%.2f",
                                    p.getX(), y, p.getZ(), p.getYaw()));
                            g.cfg.save();
                            c.getSource().sendFeedback(() -> Text.literal("Кнопка сохранена для следующего раунда."), false);
                            return 1;
                        }))))
                .then(CommandManager.literal("elevator_button_clear").then(CommandManager.argument("floor", com.mojang.brigadier.arguments.IntegerArgumentType.integer(0, 4)).executes(c -> {
                    int floor = com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "floor");
                    boolean removed = g.cfg.factoryElevatorButtons != null && g.cfg.factoryElevatorButtons.remove(Integer.toString(floor)) != null;
                    if (removed) g.cfg.save();
                    c.getSource().sendFeedback(() -> Text.literal(removed ? "Кнопка удалена из настроек." : "Кнопка не найдена."), false);
                    return removed ? 1 : 0;
                })))
                .then(CommandManager.literal("elevator_secret").executes(c -> {
                    boolean ok = g.unlockFactorySecret();
                    c.getSource().sendFeedback(() -> Text.literal(ok ? "Секретный этаж открыт до конца раунда." : "Фабрика сейчас не запущена."), false);
                    return ok ? 1 : 0;
                }))
                .then(CommandManager.literal("blower").executes(c -> {
                    ServerPlayerEntity p = c.getSource().getPlayerOrThrow();
                    g.cfg.factoryBlower = String.format(java.util.Locale.ROOT, "%.3f,%.3f,%.3f,%.2f,%.2f",
                            p.getX(), p.getY(), p.getZ(), p.getYaw(), p.getPitch());
                    g.cfg.save();
                    c.getSource().sendFeedback(() -> Text.literal("Положение и направление потока сохранены для следующего старта фабрики."), false);
                    return 1;
                }))
                .then(CommandManager.literal("blower_clear").executes(c -> {
                    g.cfg.factoryBlower = "";
                    g.cfg.save();
                    c.getSource().sendFeedback(() -> Text.literal("Точка потока удалена для следующего раунда."), false);
                    return 1;
                }))
                .then(CommandManager.literal("lift").executes(c -> {
                    ServerPlayerEntity p = c.getSource().getPlayerOrThrow();
                    g.cfg.factoryLift = String.format(java.util.Locale.ROOT, "%.3f,%.3f,%.3f,%.2f",
                            p.getX(), p.getY(), p.getZ(), p.getYaw());
                    g.cfg.save();
                    c.getSource().sendFeedback(() -> Text.literal("Положение модели подъёмника сохранено для следующего старта фабрики."), false);
                    return 1;
                }))
                .then(CommandManager.literal("lift_clear").executes(c -> {
                    g.cfg.factoryLift = "";
                    g.cfg.save();
                    c.getSource().sendFeedback(() -> Text.literal("Точка модели подъёмника удалена."), false);
                    return 1;
                }))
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
                .then(CommandManager.literal("rubilnik_add").then(CommandManager.argument("id", StringArgumentType.word()).executes(c -> {
                    ServerPlayerEntity p = c.getSource().getPlayerOrThrow();
                    String id = StringArgumentType.getString(c, "id");
                    boolean ok = g.addRubilnik(id, p.getPos(), p.getYaw());
                    c.getSource().sendFeedback(() -> Text.literal(ok ? "Рубильник добавлен: " + id : "ID уже занят или зарезервирован"), false);
                    return ok ? 1 : 0;
                })))
                .then(CommandManager.literal("rubilnik_remove").then(CommandManager.argument("id", StringArgumentType.word()).executes(c -> {
                    boolean ok = g.removeRubilnik(StringArgumentType.getString(c, "id"));
                    c.getSource().sendFeedback(() -> Text.literal(ok ? "Рубильник удалён" : "Рубильник не найден"), false);
                    return ok ? 1 : 0;
                })))
                .then(CommandManager.literal("rubilnik_list").executes(c -> {
                    var ids = g.rubilnikIds();
                    c.getSource().sendFeedback(() -> Text.literal(ids.isEmpty() ? "Рубильников нет" : String.join(", ", ids)), false);
                    return ids.size();
                }))
                .then(CommandManager.literal("lever")
                        .then(CommandManager.literal("vents").executes(c -> {
                            ServerPlayerEntity p = c.getSource().getPlayerOrThrow();
                            g.levers.place("vents", p.getPos(), p.getYaw());
                            c.getSource().sendFeedback(() -> Text.literal("Рычаг блокировки выходов поставлен здесь"), false);
                            return 1;
                        }))
                        .then(CommandManager.literal("cold").executes(c -> {
                            ServerPlayerEntity p = c.getSource().getPlayerOrThrow();
                            g.levers.place("cold", p.getPos(), p.getYaw());
                            c.getSource().sendFeedback(() -> Text.literal("Рычаг холодного воздуха поставлен здесь"), false);
                            return 1;
                        })))
                .then(CommandManager.literal("vent")
                        .then(CommandManager.literal("add").then(CommandManager.argument("id", StringArgumentType.word())
                                .executes(c -> addVent(g, c.getSource(), StringArgumentType.getString(c, "id"), false))
                                .then(CommandManager.literal("lock").executes(c ->
                                        addVent(g, c.getSource(), StringArgumentType.getString(c, "id"), true)))))
                        .then(CommandManager.literal("back").then(CommandManager.argument("id", StringArgumentType.word()).executes(c -> {
                            ServerPlayerEntity p = c.getSource().getPlayerOrThrow();
                            String id = StringArgumentType.getString(c, "id");
                            boolean ok = g.vents.setBack(id, p.getPos());
                            c.getSource().sendFeedback(() -> Text.literal(ok ? "Задняя точка «" + id + "» перенесена сюда" : "Нет такого блока"), false);
                            return ok ? 1 : 0;
                        })))
                        .then(CommandManager.literal("link").then(CommandManager.argument("a", StringArgumentType.word())
                                .then(CommandManager.argument("b", StringArgumentType.word()).executes(c -> {
                                    boolean ok = g.vents.link(StringArgumentType.getString(c, "a"), StringArgumentType.getString(c, "b"), true);
                                    c.getSource().sendFeedback(() -> Text.literal(ok ? "Блоки связаны" : "Проверьте id"), false);
                                    return ok ? 1 : 0;
                                }))))
                        .then(CommandManager.literal("unlink").then(CommandManager.argument("a", StringArgumentType.word())
                                .then(CommandManager.argument("b", StringArgumentType.word()).executes(c -> {
                                    boolean ok = g.vents.link(StringArgumentType.getString(c, "a"), StringArgumentType.getString(c, "b"), false);
                                    c.getSource().sendFeedback(() -> Text.literal(ok ? "Связь убрана" : "Проверьте id"), false);
                                    return ok ? 1 : 0;
                                }))))
                        .then(CommandManager.literal("remove").then(CommandManager.argument("id", StringArgumentType.word()).executes(c -> {
                            boolean ok = g.vents.remove(StringArgumentType.getString(c, "id"));
                            c.getSource().sendFeedback(() -> Text.literal(ok ? "Блок удалён" : "Нет такого блока"), false);
                            return ok ? 1 : 0;
                        })))
                        .then(CommandManager.literal("list").executes(c -> {
                            java.util.List<String> lines = g.vents.describe();
                            c.getSource().sendFeedback(() -> Text.literal(lines.isEmpty() ? "Блоков вентиляции нет" : String.join("\n", lines)), false);
                            return lines.size();
                        }))
                        .then(CommandManager.literal("lock").executes(c -> {
                            g.vents.lockVents(true);
                            c.getSource().sendFeedback(() -> Text.literal("Выходы из вентиляции закрыты"), false);
                            return 1;
                        }))
                        .then(CommandManager.literal("unlock").executes(c -> {
                            g.vents.lockVents(false);
                            c.getSource().sendFeedback(() -> Text.literal("Выходы из вентиляции открыты"), false);
                            return 1;
                        })))
                .then(CommandManager.literal("shop").then(CommandManager.literal("items").executes(c -> {
                    ServerPlayerEntity p = c.getSource().getPlayerOrThrow();
                    g.shop.place(p.getPos(), p.getYaw(), "items");
                    c.getSource().sendFeedback(() -> Text.literal("Доска предметов поставлена перед вами"), false);
                    return 1;
                })).then(CommandManager.literal("upgrades").executes(c -> {
                    ServerPlayerEntity p = c.getSource().getPlayerOrThrow();
                    g.shop.place(p.getPos(), p.getYaw(), "upgrades");
                    c.getSource().sendFeedback(() -> Text.literal("Доска усилений поставлена перед вами"), false);
                    return 1;
                })))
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
