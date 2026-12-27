package com.maniac.mod.location.camp;

import net.minecraft.util.math.Vec3d;
import java.util.Map;
import java.util.Iterator;
import java.util.HashMap;
import com.maniac.mod.game.Game.Obj;
import com.maniac.mod.game.Game.PState;
import com.maniac.mod.game.Game.Role;
import com.maniac.mod.game.Game;
import com.maniac.mod.game.Items;
import com.maniac.mod.location.Location;
import java.util.*;
import net.minecraft.block.BlockState;
import net.minecraft.block.DoorBlock;
import net.minecraft.block.enums.DoubleBlockHalf;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;

/** The summer camp: doors and locks, item generator and escape methods. */
public final class CampLocation implements Location {
    final Game g;
    final CampItems items;
    final CampEscapes escapes;
    final List<Camp.Lock> locks = new ArrayList<>();
    final Map<BlockPos, Integer> maniacDoors = new HashMap<>();

    public CampLocation(Game g) {
        this.g = g;
        this.items = new CampItems(g);
        this.escapes = new CampEscapes(g);
    }

    @Override
    public void reset(ServerWorld w) {
        locks.clear(); locks.addAll(Camp.locks());
        maniacDoors.clear();
        escapes.reset(w);
        for (Camp.Lock l : locks) for (BlockPos p : l.doors()) closeDoor(w, p);
        for (int[] d : Camp.PLAIN_DOORS) closeDoor(w, new BlockPos(d[0], d[1], d[2]));
    }

    @Override
    public void generateItems(ServerWorld w) {
        items.generate(w);
    }

    @Override
    public void spawnEscapes(ServerWorld w) {
        escapes.spawn(w);
        for (Camp.Lock l : locks) if (l.key().equals("crowbar"))
            for (BlockPos p : l.doors()) com.maniac.mod.game.BoardedDoors.spawn(w, p);
    }

    @Override
    public ActionResult onUseEntity(ServerPlayerEntity p, PState s, Obj o) {
        return escapes.onUseEntity(p, s, o);
    }

    @Override
    public ActionResult onUseBlock(ServerPlayerEntity p, BlockPos pos, PState s) {
        ActionResult r = escapes.onUseBlock(p, pos, s);
        if (r != null) return r;
        ServerWorld w = g.world();
        ItemStack h = g.held(p);
        // doors
        BlockState bs = w.getBlockState(pos);
        if (bs.getBlock() instanceof DoorBlock) {
            BlockPos lower = bs.get(DoorBlock.HALF) == DoubleBlockHalf.UPPER ? pos.down() : pos;
            Camp.Lock lock = locks.stream()
                    .filter(l -> l.doors().stream()
                            .anyMatch(d -> d.equals(lower) || d.equals(lower.up()) || d.equals(lower.down())))
                    .findFirst().orElse(null);
            if (lock == null) return ActionResult.PASS;
            if (lock.key().equals("roof")) { g.notice(p, "Дверь на крышу откроется, когда прибудет полиция", 3); return ActionResult.FAIL; }
            if (s.role == Role.MANIAC && !lock.key().equals("crowbar")) {
                BlockState ls = w.getBlockState(lower);
                if (ls.getBlock() instanceof DoorBlock door && !maniacDoors.containsKey(lower)) {
                    if (!ls.get(DoorBlock.OPEN)) door.setOpen(p, w, ls, lower, true);
                    maniacDoors.put(lower, 40);
                }
                return ActionResult.SUCCESS;
            }
            NbtCompound d = Items.data(h);
            if (s.role != Role.MANIAC && Items.mid(h).equals("key") && d.getString("key").equals(lock.key())) {
                locks.remove(lock);
                maniacDoors.keySet().removeIf(k -> lock.doors().contains(k) || lock.doors().contains(k.up()) || lock.doors().contains(k.down()));
                if (lock.key().equals("crowbar")) {
                    g.spendCrowbar(p, h, 2);
                    for (BlockPos door : lock.doors()) com.maniac.mod.game.BoardedDoors.remove(w, door);
                } else {
                    int uses = d.getInt("uses") - 1;
                    if (uses <= 0) g.consumeHeld(p);
                    else { d.putInt("uses", uses); Items.setData(h, d); }
                }
                w.playSound(null, pos, lock.key().equals("crowbar") ? net.minecraft.sound.SoundEvents.ENTITY_ZOMBIE_BREAK_WOODEN_DOOR
                        : net.minecraft.sound.SoundEvents.BLOCK_IRON_TRAPDOOR_OPEN, net.minecraft.sound.SoundCategory.BLOCKS, 0.8f, 1.3f);
                g.notice(p, lock.key().equals("crowbar") ? "Дверь вскрыта" : "Дверь отперта", 1);
                return ActionResult.PASS;
            }
            String need = lock.key().equals("crowbar") ? "Заколочено — нужна монтировка"
                    : "Заперто — нужен ключ от " + Items.KEYS.get(lock.key()).label();
            g.notice(p, need, 3);
            w.playSound(null, pos, net.minecraft.sound.SoundEvents.BLOCK_WOODEN_DOOR_CLOSE, net.minecraft.sound.SoundCategory.BLOCKS, 0.5f, 1.6f);
            return ActionResult.FAIL;
        }
        return null;
    }

    void tickManiacDoors(ServerWorld w) {
        if (maniacDoors.isEmpty()) return;
        Iterator<Map.Entry<BlockPos, Integer>> it = maniacDoors.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<BlockPos, Integer> e = it.next();
            BlockPos lower = e.getKey();
            com.maniac.mod.game.LockedDoorGuard.tick(g, w, lower);
            int left = e.getValue() - 1;
            if (left <= 0) {
                closeDoor(w, lower);
                it.remove();
            } else e.setValue(left);
        }
    }

    void closeDoor(ServerWorld w, BlockPos p) {
        for (BlockPos q : new BlockPos[]{p, p.down()}) {
            BlockState s = w.getBlockState(q);
            if (s.getBlock() instanceof DoorBlock door && s.get(DoorBlock.HALF) == DoubleBlockHalf.LOWER) {
                door.setOpen(null, w, s, q, false);
                return;
            }
        }
    }

    @Override
    public void onHoldComplete(ServerPlayerEntity p, String key) {
        escapes.onHoldComplete(p, key);
    }

    @Override
    public void tick(ServerWorld w) {
        escapes.tick(w);
        tickManiacDoors(w);
    }

    @Override
    public String escapeAt(Box box, boolean policeArrived) {
        return escapes.escapeAt(box, policeArrived && !g.cfg.escapeHelicopter);
    }

    @Override
    public boolean policeCalled() {
        return escapes.policeCalled();
    }

    @Override
    public void markPoliceCalled() {
        escapes.markPoliceCalled();
    }

    @Override
    public void openRoof() {
        locks.removeIf(l -> l.key().equals("roof"));
    }

    @Override
    public boolean phonePowerReady() { return escapes.panelFixed && !g.isBlackout(); }
}
