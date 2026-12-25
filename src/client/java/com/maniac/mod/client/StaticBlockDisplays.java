package com.maniac.mod.client;

import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.GlUsage;
import net.minecraft.client.gl.VertexBuffer;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BuiltBuffer;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.DisplayEntityRenderer;
import net.minecraft.client.render.entity.EntityRenderDispatcher;
import net.minecraft.client.render.entity.state.BlockDisplayEntityRenderState;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.resource.ResourceManager;
import net.minecraft.resource.ResourceType;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Batches visible, stationary block displays by section and render layer. Render-thread only. */
public final class StaticBlockDisplays {
    private static final Logger LOGGER = LoggerFactory.getLogger("maniac/static-displays");
    private static final boolean ENABLED = !Boolean.getBoolean("maniac.disableStaticDisplayBatching");
    private static final Map<Section, List<Pending>> pending = new HashMap<>();
    private static final Map<Section, Mesh> meshes = new HashMap<>();
    private static boolean collecting, replaying, failed;
    private static long frame;

    private record Section(int x, int y, int z, RenderLayer layer) {}
    private record Snapshot(int id, double x, double y, double z, float yaw, float pitch,
                            BlockState block, DisplayEntity.RenderState state, int light) {}
    private record Pending(DisplayEntity.BlockDisplayEntity entity, Snapshot snapshot,
                           double x, double y, double z, float delta, MatrixStack matrices,
                           VertexConsumerProvider consumers) {}
    private static final class Mesh {
        final List<Snapshot> snapshots;
        final VertexBuffer buffer;
        long used;
        Mesh(List<Snapshot> snapshots, VertexBuffer buffer, long used) {
            this.snapshots = snapshots;
            this.buffer = buffer;
            this.used = used;
        }
    }

    private StaticBlockDisplays() {}

    public static void register() {
        WorldRenderEvents.BEFORE_ENTITIES.register(context -> {
            pending.clear();
            frame++;
            collecting = ENABLED && !failed;
        });
        WorldRenderEvents.AFTER_ENTITIES.register(StaticBlockDisplays::finish);
        WorldRenderEvents.END.register(context -> { collecting = false; pending.clear(); });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> clear());
        ResourceManagerHelper.get(ResourceType.CLIENT_RESOURCES).registerReloadListener(
                new SimpleSynchronousResourceReloadListener() {
                    @Override public Identifier getFabricId() { return Identifier.of("maniac", "static_display_meshes"); }
                    @Override public void reload(ResourceManager manager) { clear(); }
                });
    }

    public static void clear() {
        collecting = false;
        pending.clear();
        for (Mesh mesh : meshes.values()) mesh.buffer.close();
        meshes.clear();
    }

    /** Called before the vanilla dispatcher renders an entity. */
    public static boolean collect(Entity entity, double x, double y, double z, float delta,
                                  MatrixStack matrices, VertexConsumerProvider consumers, int light) {
        if (!collecting || replaying || !(entity instanceof DisplayEntity.BlockDisplayEntity display)) return false;
        if (display.isGlowing() || display.isOnFire() || display.hasCustomName() || display.isInvisible()
                || display.getBillboardMode() != DisplayEntity.BillboardMode.FIXED
                || display.getInterpolationDuration() != 0 || display.getTeleportDuration() != 0
                || display.prevX != display.getX() || display.prevY != display.getY() || display.prevZ != display.getZ()
                || display.prevYaw != display.getYaw() || display.prevPitch != display.getPitch()
                || display.getRenderState() == null || display.getData() == null) return false;
        var dispatcher = MinecraftClient.getInstance().getEntityRenderDispatcher();
        if (dispatcher.shouldRenderHitboxes() || display.getRenderState().shadowRadius().lerp(1) > 0) return false;
        Vec3d camera = dispatcher.camera.getPos();
        if (Math.abs(x + camera.x - display.getX()) > 0.00001
                || Math.abs(y + camera.y - display.getY()) > 0.00001
                || Math.abs(z + camera.z - display.getZ()) > 0.00001) return false;
        if (dispatcher.getRenderer(display).getClass() != DisplayEntityRenderer.BlockDisplayEntityRenderer.class) return false;
        BlockState block = display.getBlockState();
        if (block.getRenderType() != BlockRenderType.MODEL) return false;
        RenderLayer layer = RenderLayers.getEntityBlockLayer(block);
        // Translucent geometry needs per-frame sorting with other transparent objects.
        if (layer.isTranslucent()) return false;
        Section section = new Section((int) Math.floor(display.getX()) >> 4,
                (int) Math.floor(display.getY()) >> 4, (int) Math.floor(display.getZ()) >> 4, layer);
        Snapshot snapshot = new Snapshot(display.getId(), display.getX(), display.getY(), display.getZ(),
                display.getYaw(), display.getPitch(), block, display.getRenderState(), light);
        pending.computeIfAbsent(section, key -> new ArrayList<>())
                .add(new Pending(display, snapshot, x, y, z, delta, matrices, consumers));
        return true;
    }

    private static void finish(WorldRenderContext context) {
        collecting = false;
        if (frame % 120 == 0) meshes.entrySet().removeIf(entry -> {
            if (frame - entry.getValue().used <= 120) return false;
            entry.getValue().buffer.close();
            return true;
        });
        if (pending.isEmpty()) return;
        EntityRenderDispatcher dispatcher = MinecraftClient.getInstance().getEntityRenderDispatcher();
        Vec3d camera = context.camera().getPos();
        try {
            for (var entry : pending.entrySet()) {
                Section section = entry.getKey();
                List<Pending> items = entry.getValue();
                items.sort(Comparator.comparingInt(p -> p.snapshot.id));
                if (items.size() < 4) { replay(dispatcher, items); continue; }
                List<Snapshot> snapshots = items.stream().map(Pending::snapshot).toList();
                Mesh mesh = meshes.get(section);
                try {
                    if (mesh == null || !mesh.snapshots.equals(snapshots)) {
                        Mesh replacement = build(dispatcher, section, items, snapshots);
                        if (mesh != null) mesh.buffer.close();
                        meshes.remove(section);
                        if (replacement == null) { replay(dispatcher, items); continue; }
                        mesh = replacement;
                        meshes.put(section, mesh);
                    }
                    mesh.used = frame;
                    Matrix4f modelView = new Matrix4f(context.positionMatrix()).translate(
                            (float) (section.x * 16.0 - camera.x), (float) (section.y * 16.0 - camera.y),
                            (float) (section.z * 16.0 - camera.z));
                    section.layer.startDrawing();
                    try {
                        if (RenderSystem.getShader() == null) throw new IllegalStateException("Display shader unavailable");
                        mesh.buffer.bind();
                        mesh.buffer.draw(modelView, context.projectionMatrix(), RenderSystem.getShader());
                    } finally {
                        VertexBuffer.unbind();
                        section.layer.endDrawing();
                    }
                } catch (RuntimeException exception) {
                    LOGGER.warn("Static display batching failed; using vanilla rendering", exception);
                    failed = true;
                    replay(dispatcher, items);
                }
            }
            if (failed) clear();
        } finally { pending.clear(); }
    }

    private static Mesh build(EntityRenderDispatcher dispatcher, Section section, List<Pending> items,
                              List<Snapshot> snapshots) {
        RenderLayer layer = section.layer;
        try (BufferAllocator allocator = new BufferAllocator(Math.max(4096, items.size() * 1024))) {
            BufferBuilder builder = new BufferBuilder(allocator, layer.getDrawMode(), layer.getVertexFormat());
            VertexConsumerProvider provider = requested -> {
                if (requested != layer) throw new IllegalStateException("Unexpected display render layer");
                return builder;
            };
            MatrixStack matrices = new MatrixStack();
            for (Pending item : items) {
                Snapshot s = item.snapshot;
                var renderer = (DisplayEntityRenderer.BlockDisplayEntityRenderer) dispatcher.getRenderer(item.entity);
                BlockDisplayEntityRenderState state = renderer.getAndUpdateRenderState(item.entity, item.delta);
                matrices.push();
                matrices.translate(s.x - section.x * 16.0, s.y - section.y * 16.0, s.z - section.z * 16.0);
                Vec3d offset = renderer.getPositionOffset(state);
                matrices.translate(offset);
                renderer.render(state, matrices, provider, s.light);
                matrices.pop();
            }
            BuiltBuffer data = builder.endNullable();
            if (data == null) return null;
            VertexBuffer buffer = new VertexBuffer(GlUsage.STATIC_WRITE);
            try { buffer.bind(); buffer.upload(data); }
            catch (RuntimeException exception) { buffer.close(); throw exception; }
            finally { VertexBuffer.unbind(); }
            return new Mesh(snapshots, buffer, frame);
        }
    }

    private static void replay(EntityRenderDispatcher dispatcher, List<Pending> items) {
        replaying = true;
        try {
            for (Pending item : items)
                dispatcher.render(item.entity, item.x, item.y, item.z, item.delta, item.matrices,
                        item.consumers, item.snapshot.light);
        } finally { replaying = false; }
    }
}
