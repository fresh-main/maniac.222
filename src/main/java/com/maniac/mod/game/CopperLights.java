package com.maniac.mod.game;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.BulbBlock;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.chunk.WorldChunk;

import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.PriorityQueue;

/** Server-side lighting for loaded copper bulbs, including waxed variants. */
public final class CopperLights {
    private CopperLights() {}

    private static final int MIN_ON_TICKS = 300;
    private static final int MAX_ON_TICKS = 1200;
    private static final Map<ServerWorld, WorldLights> WORLDS = new IdentityHashMap<>();

    private static final class Lamp implements Comparable<Lamp> {
        final BlockPos pos;
        long due;
        boolean initialized, off, doubleFlicker;
        Lamp(BlockPos pos, long due) { this.pos = pos; this.due = due; }
        @Override public int compareTo(Lamp other) { return Long.compare(due, other.due); }
    }

    private static final class WorldLights {
        final Map<BlockPos, Lamp> lamps = new HashMap<>();
        final Map<Long, java.util.Set<BlockPos>> chunks = new HashMap<>();
        final PriorityQueue<Lamp> due = new PriorityQueue<>();
        final java.util.Set<Long> arrived = new java.util.HashSet<>();

        void add(BlockPos pos, long time) {
            BlockPos key = pos.toImmutable();
            if (lamps.containsKey(key)) return;
            Lamp lamp = new Lamp(key, time + 1);
            lamps.put(key, lamp);
            due.add(lamp);
            chunks.computeIfAbsent(chunkKey(key), k -> new java.util.HashSet<>()).add(key);
        }

        void remove(BlockPos pos) {
            lamps.remove(pos);
            var set = chunks.get(chunkKey(pos));
            if (set != null) set.remove(pos);
        }
    }

    private static long chunkKey(BlockPos pos) {
        return ChunkPos.toLong(pos.getX() >> 4, pos.getZ() >> 4);
    }

    private static volatile boolean dark;
    private static volatile Thread probe;
    // Every light switched off by a blackout; true where the block's "lit" property has to be restored.
    private static final Map<BlockPos, Boolean> dimmed = new HashMap<>();

    /** True while luminance reads as zero; the thread searching for light sources still sees the real value. */
    public static boolean blackedOut() {
        return dark && Thread.currentThread() != probe;
    }

    public static void setDark(ServerWorld world, boolean value) {
        if (dark == value) return;
        dark = value;
        WorldLights lights = WORLDS.get(world);
        if (lights == null) return;
        for (long key : java.util.List.copyOf(lights.chunks.keySet())) apply(world, key);
        lights.arrived.clear();
    }

    private static void apply(ServerWorld world, long key) {
        int cx = ChunkPos.getPackedX(key), cz = ChunkPos.getPackedZ(key);
        WorldChunk chunk = world.getChunkManager().getWorldChunk(cx, cz);
        if (chunk == null) return;
        var light = world.getChunkManager().getLightingProvider();
        if (!dark) {
            var it = dimmed.entrySet().iterator();
            while (it.hasNext()) {
                var e = it.next();
                BlockPos pos = e.getKey();
                if (chunkKey(pos) != key) continue;
                BlockState state = world.getBlockState(pos);
                if (e.getValue() && state.contains(Properties.LIT)) setState(world, pos, state.with(Properties.LIT, true));
                light.checkBlock(pos);
                it.remove();
            }
            return;
        }
        java.util.List<BlockPos> found = new java.util.ArrayList<>();
        probe = Thread.currentThread();
        var sections = chunk.getSectionArray();
        for (int i = 0; i < sections.length; i++) {
            var section = sections[i];
            if (section == null || !section.hasAny(s -> s.getLuminance() > 0)) continue;
            int baseY = world.sectionIndexToCoord(i) << 4;
            for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++)
                if (section.getBlockState(x, y, z).getLuminance() > 0)
                    found.add(new BlockPos((cx << 4) + x, baseY + y, (cz << 4) + z));
        }
        probe = null;
        for (BlockPos pos : found) {
            BlockState state = world.getBlockState(pos);
            boolean lit = state.contains(Properties.LIT) && state.get(Properties.LIT);
            if (lit) setState(world, pos, state.with(Properties.LIT, false));
            dimmed.merge(pos, lit, Boolean::logicalOr);
            light.checkBlock(pos);
        }
    }

    private static void setState(ServerWorld world, BlockPos pos, BlockState state) {
        world.setBlockState(pos, state, Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
    }

    public static void register() {
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            for (ServerWorld world : server.getWorlds()) setDark(world, false);
        });
        ServerChunkEvents.CHUNK_LOAD.register(CopperLights::load);
        ServerChunkEvents.CHUNK_UNLOAD.register(CopperLights::unload);
        ServerTickEvents.END_WORLD_TICK.register(CopperLights::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> { WORLDS.clear(); dimmed.clear(); dark = false; });
    }

    private static void load(ServerWorld world, WorldChunk chunk) {
        WorldLights lights = WORLDS.computeIfAbsent(world, w -> new WorldLights());
        long key = chunk.getPos().toLong();
        if (lights.chunks.containsKey(key)) return;
        lights.chunks.put(key, new java.util.HashSet<>());
        if (dark || !dimmed.isEmpty()) lights.arrived.add(key);
        var sections = chunk.getSectionArray();
        int baseX = chunk.getPos().getStartX(), baseZ = chunk.getPos().getStartZ();
        for (int i = 0; i < sections.length; i++) {
            var section = sections[i];
            if (section == null || !section.hasAny(s -> s.getBlock() instanceof BulbBlock)) continue;
            int baseY = world.sectionIndexToCoord(i) << 4;
            for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                if (section.getBlockState(x, y, z).getBlock() instanceof BulbBlock) {
                    lights.add(new BlockPos(baseX + x, baseY + y, baseZ + z), world.getTime());
                }
            }
        }
    }

    private static void unload(ServerWorld world, WorldChunk chunk) {
        WorldLights lights = WORLDS.get(world);
        if (lights == null) return;
        var positions = lights.chunks.remove(chunk.getPos().toLong());
        if (positions != null) for (BlockPos pos : positions) lights.lamps.remove(pos);
    }

    public static void changed(ServerWorld world, BlockPos pos, BlockState oldState, BlockState newState) {
        boolean wasBulb = oldState.getBlock() instanceof BulbBlock;
        boolean isBulb = newState.getBlock() instanceof BulbBlock;
        if (wasBulb == isBulb) return;
        WorldLights lights = WORLDS.get(world);
        if (lights == null || !lights.chunks.containsKey(chunkKey(pos))) return;
        if (isBulb) lights.add(pos, world.getTime());
        else lights.remove(pos);
    }

    private static void tick(ServerWorld world) {
        WorldLights lights = WORLDS.get(world);
        if (lights == null) return;
        if (!lights.arrived.isEmpty()) {
            for (long key : java.util.List.copyOf(lights.arrived)) apply(world, key);
            lights.arrived.clear();
        }
        if (dark) return;
        long now = world.getTime();
        while (!lights.due.isEmpty() && lights.due.peek().due <= now) {
            Lamp lamp = lights.due.poll();
            if (lights.lamps.get(lamp.pos) != lamp) continue;
            BlockState state = world.getBlockState(lamp.pos);
            if (!(state.getBlock() instanceof BulbBlock)) {
                lights.remove(lamp.pos);
                continue;
            }
            if (!lamp.initialized) {
                lamp.initialized = true;
                setLit(world, lamp.pos, state, true);
                // Recalculate light for bulbs already lit in a saved chunk as well.
                world.getChunkManager().getLightingProvider().checkBlock(lamp.pos);
                lamp.due = now + MIN_ON_TICKS + world.getRandom().nextInt(MAX_ON_TICKS - MIN_ON_TICKS + 1);
            } else if (lamp.off) {
                lamp.off = false;
                setLit(world, lamp.pos, state, true);
                if (lamp.doubleFlicker) {
                    lamp.doubleFlicker = false;
                    lamp.due = now + 3 + world.getRandom().nextInt(5);
                } else {
                    lamp.due = now + MIN_ON_TICKS + world.getRandom().nextInt(MAX_ON_TICKS - MIN_ON_TICKS + 1);
                }
            } else if (!state.get(BulbBlock.LIT)) {
                // Restore a bulb changed externally.
                setLit(world, lamp.pos, state, true);
                lamp.due = now + MIN_ON_TICKS + world.getRandom().nextInt(MAX_ON_TICKS - MIN_ON_TICKS + 1);
            } else {
                lamp.off = true;
                lamp.doubleFlicker = world.getRandom().nextInt(4) == 0;
                setLit(world, lamp.pos, state, false);
                lamp.due = now + 2 + world.getRandom().nextInt(5);
            }
            lights.due.add(lamp);
        }
    }

    private static void setLit(ServerWorld world, BlockPos pos, BlockState state, boolean lit) {
        if (state.get(BulbBlock.LIT) != lit) {
            world.setBlockState(pos, state.with(BulbBlock.LIT, lit), Block.NOTIFY_ALL);
        }
    }
}
