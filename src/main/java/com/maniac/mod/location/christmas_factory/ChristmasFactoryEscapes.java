package com.maniac.mod.location.christmas_factory;

import com.maniac.mod.game.Ents;
import com.maniac.mod.game.Game;
import com.maniac.mod.game.Items;
import com.maniac.mod.net.Net;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.Blocks;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ModelTransformationMode;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Main exit of the factory. All progress is shared by the round. */
public final class ChristmasFactoryEscapes {
    private static final String PANEL = "factory_exit_panel";
    private static final String COMPUTER = "factory_exit_computer";
    private final Game g;
    private boolean panelFixed, authorized, turnstilesOpen;
    private String code;
    private final Map<BlockPos, BlockState> closedBlocks = new HashMap<>();
    private final Map<UUID, Long> terminals = new HashMap<>();

    public ChristmasFactoryEscapes(Game g) {
        this.g = g;
    }

    public void reset(ServerWorld w) {
        closedBlocks.forEach((pos, state) -> w.setBlockState(pos, state, Block.NOTIFY_LISTENERS | Block.FORCE_STATE));
        closedBlocks.clear();
        terminals.clear();
        panelFixed = authorized = turnstilesOpen = false;
        code = null;
    }

    public void spawn(ServerWorld w) {
        code = Integer.toString(10000 + g.rnd.nextInt(90000));
        if (ChristmasFactory.EXIT_COMPUTER != null) {
            g.obj(w, Vec3d.ofBottomCenter(ChristmasFactory.EXIT_COMPUTER), 1.15f, 1.15f, COMPUTER);
        }
        if (ChristmasFactory.ELECTRICAL_PANEL != null) {
            g.obj(w, ChristmasFactory.ELECTRICAL_PANEL, 0.8f, 1f, PANEL);
        }
        var spots = ChristmasFactory.EXIT_NOTE_SPOTS;
        if (!spots.isEmpty()) {
            Vec3d at = Vec3d.ofBottomCenter(spots.get(g.rnd.nextInt(spots.size())));
            ItemStack note = Items.factoryExitNote(code);
            var display = Ents.display(w, at.add(0, 0.08, 0), note.copy(),
                    ModelTransformationMode.GROUND, 0, null, new Quaternionf(), new Vector3f(1));
            var hit = Ents.interaction(w, at, 0.65f, 0.35f);
            if (hit != null) g.objs.put(hit.getUuid(), new Game.Obj("pickup", note,
                    display == null ? null : display.getUuid(), null));
        }
    }

    private boolean survivor(Game.PState s) {
        return s.role == Game.Role.PEACEFUL || s.role == Game.Role.POLICE;
    }

    private boolean powered() {
        return panelFixed && !g.isBlackout();
    }

    public boolean phonePowerReady() { return powered(); }

    public ActionResult onUseEntity(ServerPlayerEntity p, Game.PState s, Game.Obj o) {
        if (o.kind().equals(COMPUTER)) {
            if (!survivor(s)) {
                g.notice(p, "Маньяку это ни к чему", 0);
            } else if (!powered()) {
                g.notice(p, panelFixed ? "Компьютер без питания. Восстановите общий свет"
                        : "Компьютер без питания. Почините электрощиток", 3);
            } else if (authorized) {
                g.notice(p, "Код уже подтверждён. Нажмите кнопку в комнате охраны", 1);
            } else if (code != null) {
                terminals.put(p.getUuid(), g.currentTick());
                ServerPlayNetworking.send(p, new Net.FactoryTerminal(true));
            }
            return ActionResult.SUCCESS;
        }
        if (!o.kind().equals(PANEL)) return null;
        if (!survivor(s)) {
            g.notice(p, "Маньяку это ни к чему", 0);
            return ActionResult.FAIL;
        }
        if (panelFixed) {
            g.notice(p, "Щиток уже починен", 0);
        } else if (!Items.mid(g.held(p)).equals("screwdriver")) {
            g.notice(p, "Щиток сломан — нужна отвёртка", 3);
        } else {
            g.hold(p, s, PANEL, 60, "Ремонт электрощитка");
        }
        return ActionResult.SUCCESS;
    }

    public void onHoldComplete(ServerPlayerEntity p, String key) {
        if (!PANEL.equals(key) || panelFixed || !survivor(g.st(p))
                || !Items.mid(g.held(p)).equals("screwdriver")) return;
        g.consumeHeld(p);
        panelFixed = true;
        g.panelVisual.repair(g.world());
        g.shop.reward(p, g.repairReward, "Починка");
        Vec3d at = ChristmasFactory.ELECTRICAL_PANEL;
        if (at != null) Ents.playAt(g.world(), at, "custom.sounds.power_up", 1, 1);
        g.notice(p, g.isBlackout() ? "Электрощиток починен. Восстановите общий свет"
                : "Электрощиток починен. Компьютер запитан", 1);
    }

    public ActionResult onUseBlock(ServerPlayerEntity p, BlockPos pos, Game.PState s) {
        BlockPos computer = ChristmasFactory.EXIT_COMPUTER;
        BlockPos button = ChristmasFactory.EXIT_BUTTON;
        BlockPos door = ChristmasFactory.EXIT_DOOR;
        boolean isDoor = door != null && (door.equals(pos) || door.up().equals(pos));
        if (!pos.equals(button) && !isDoor) return null;
        if (!survivor(s)) {
            g.notice(p, "Мне нет смысла сбегать", 0);
            return ActionResult.FAIL;
        }
        if (isDoor) {
            if (!turnstilesOpen) g.notice(p, "Сначала разблокируйте турникеты", 3);
            else g.escape(p, "через главный выход");
        } else {
            if (turnstilesOpen) g.notice(p, "Турникеты уже открыты", 0);
            else if (!authorized) g.notice(p, "Сначала подтвердите код на компьютере директора", 3);
            else {
                ServerWorld w = g.world();
                for (BlockPos block : BlockPos.iterate(ChristmasFactory.EXIT_TURNSTILE_MIN, ChristmasFactory.EXIT_TURNSTILE_MAX)) {
                    BlockState state = w.getBlockState(block);
                    if (state.isOf(Blocks.IRON_TRAPDOOR) || state.isOf(Blocks.BARRIER)) {
                        closedBlocks.putIfAbsent(block.toImmutable(), state);
                    }
                }
                if (closedBlocks.isEmpty()) {
                    g.notice(p, "Блоки турникетов не найдены", 3);
                    return ActionResult.FAIL;
                }
                for (BlockPos block : closedBlocks.keySet()) {
                    w.setBlockState(block, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
                }
                turnstilesOpen = true;
                Ents.playAt(w, Vec3d.ofCenter(pos), "minecraft:block.iron_door.open", 1, 1);
                g.noticeAll("Турникеты главного выхода разблокированы!", 4);
            }
        }
        return ActionResult.SUCCESS;
    }

    public void submitCode(ServerPlayerEntity p, String input) {
        Long opened = terminals.remove(p.getUuid());
        BlockPos computer = ChristmasFactory.EXIT_COMPUTER;
        if (opened == null || computer == null || !survivor(g.st(p)) || g.st(p).stun > 0
                || p.getWorld() != g.world() || p.squaredDistanceTo(Vec3d.ofCenter(computer)) > 36
                || g.currentTick() - opened > 1200 || !powered() || authorized) {
            g.notice(p, "Терминал недоступен. Откройте его снова", 3);
            return;
        }
        if (!input.matches("[0-9]{5}") || !input.equals(code)) {
            g.notice(p, "Неверный код разрешения", 2);
            return;
        }
        authorized = true;
        g.noticeAll("Код подтверждён. Кнопка в комнате охраны доступна", 1);
    }
}
