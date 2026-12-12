package com.maniac.mod.game.lever;

import com.maniac.mod.game.Ents;
import com.maniac.mod.game.Game;
import com.maniac.mod.game.Game.Role;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Cold air: survivors in the vents or next to the lever are warned for 5 seconds; whoever is still in the zone
 * when the countdown ends takes one heart of damage and sees the powder snow frost on the screen.
 * The maniac gets no feedback of any kind.
 */
public final class FreezeEffect {
    static final int COUNTDOWN_TICKS = 100;
    static final int FROST_TICKS = 60;
    static final float LEVER_RADIUS = 3f;
    static final float DAMAGE = 2f;

    static final class Run {
        final Vec3d lever;
        final UUID by;
        final Set<UUID> targets;
        int left = COUNTDOWN_TICKS;

        Run(Vec3d lever, UUID by, Set<UUID> targets) {
            this.lever = lever;
            this.by = by;
            this.targets = targets;
        }
    }

    final Game g;
    final List<Run> runs = new ArrayList<>();
    final Map<UUID, Integer> frost = new HashMap<>();

    public FreezeEffect(Game g) {
        this.g = g;
    }

    public void start(Vec3d lever, UUID by) {
        Set<UUID> targets = new HashSet<>(g.vents.getPlayersNearLever(lever, LEVER_RADIUS));
        for (ServerPlayerEntity p : g.vents.getPlayersInVent()) targets.add(p.getUuid());
        targets.removeIf(id -> !isSurvivor(g.roleOf(id)));
        Run run = new Run(lever, by, targets);
        runs.add(run);
        warn(run, 5);
    }

    public void tick() {
        Iterator<Run> it = runs.iterator();
        while (it.hasNext()) {
            Run run = it.next();
            run.left--;
            if (run.left > 0 && run.left % 20 == 0) warn(run, run.left / 20);
            if (run.left <= 0) {
                fire(run);
                it.remove();
            }
        }
        Iterator<Map.Entry<UUID, Integer>> fi = frost.entrySet().iterator();
        while (fi.hasNext()) {
            Map.Entry<UUID, Integer> e = fi.next();
            ServerPlayerEntity p = find(e.getKey());
            if (p != null) p.setFrozenTicks(139);
            if (p == null || e.getValue() - 1 <= 0) fi.remove();
            else e.setValue(e.getValue() - 1);
        }
    }

    public void reset() {
        runs.clear();
        frost.clear();
    }

    void warn(Run run, int seconds) {
        StringBuilder sb = new StringBuilder("Заморозка через");
        for (int k = 5; k >= seconds; k--) sb.append(' ').append(k).append("...");
        Text text = Text.literal(sb.toString()).formatted(Formatting.AQUA);
        for (UUID id : run.targets) {
            ServerPlayerEntity p = find(id);
            if (p == null) continue;
            p.sendMessage(text, true);
            Ents.play(p, "minecraft:block.note_block.hat", 1, 1.4f);
        }
    }

    void fire(Run run) {
        ServerPlayerEntity by = run.by == null ? null : find(run.by);
        for (UUID id : run.targets) {
            ServerPlayerEntity p = find(id);
            if (p == null || !isSurvivor(g.role(p)) || p.isSpectator()) continue;
            boolean inZone = g.vents.isPlayerInVent(id) || p.getPos().distanceTo(run.lever) <= LEVER_RADIUS;
            if (!inZone) continue;
            frost.put(id, FROST_TICKS);
            p.setFrozenTicks(139);
            Ents.play(p, "minecraft:entity.player.hurt_freeze", 1, 1);
            g.hurt(p, by, DAMAGE);
        }
    }

    static boolean isSurvivor(Role r) {
        return r == Role.PEACEFUL || r == Role.POLICE;
    }

    ServerPlayerEntity find(UUID id) {
        for (ServerPlayerEntity p : g.online()) if (p.getUuid().equals(id)) return p;
        return null;
    }
}
