package com.maniac.mod.client.render;

import com.maniac.mod.block.CompositeModelBlock;
import com.maniac.mod.block.CompositeModelBlockEntity;
import com.maniac.mod.block.CompositeModelData;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.block.SkullBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.GlUsage;
import net.minecraft.client.gl.VertexBuffer;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.block.entity.BlockEntityRenderer;
import net.minecraft.client.render.block.entity.SkullBlockEntityModel;
import net.minecraft.client.render.block.entity.SkullBlockEntityRenderer;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix4f;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.LinkedHashMap;
import java.util.Map;

/** Renders the imported heads as one atlas mesh, cached per packed light value. */
public final class CompositeModelRenderer implements BlockEntityRenderer<CompositeModelBlockEntity> {
    private static final Logger LOGGER = LoggerFactory.getLogger("maniac/composite-model");
    private static final Identifier ATLAS = Identifier.of("maniac", "textures/block/composite_model.png");
    private static final RenderLayer LAYER = RenderLayer.getEntityTranslucent(ATLAS);
    private static final Map<Integer, VertexBuffer> CACHE = new LinkedHashMap<>(16, 0.75f, true);
    private static SkullBlockEntityModel head;
    private static boolean cacheFailed;

    @Override public boolean rendersOutsideBoundingBox(CompositeModelBlockEntity entity) { return true; }

    @Override public void render(CompositeModelBlockEntity entity, float delta, MatrixStack matrices,
                                 VertexConsumerProvider consumers, int light, int overlay) {
        Direction facing = entity.getCachedState().get(CompositeModelBlock.FACING);
        matrices.push();
        try {
            matrices.translate(0.5, 0, 0.5);
            float angle = switch (facing) {
                case EAST -> -90;
                case SOUTH -> 180;
                case WEST -> 90;
                default -> 0;
            };
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(angle));
            matrices.translate(-0.5, 0, -0.5);
            drawModel(matrices, consumers, light);
        } finally { matrices.pop(); }
    }

    public static void drawModel(MatrixStack matrices, VertexConsumerProvider consumers, int light) {
            VertexBuffer mesh = null;
            if (!cacheFailed) {
                try { mesh = mesh(light); }
                catch (RuntimeException exception) {
                    cacheFailed = true;
                    LOGGER.warn("Could not cache composite model; using the regular vertex renderer", exception);
                }
            }
            if (mesh == null) {
                emit(matrices, consumers.getBuffer(LAYER), light);
                return;
            }
            Matrix4f modelView = new Matrix4f(RenderSystem.getModelViewMatrix())
                    .mul(matrices.peek().getPositionMatrix());
            LAYER.startDrawing();
            try {
                var shader = RenderSystem.getShader();
                if (shader == null) {
                    emit(matrices, consumers.getBuffer(LAYER), light);
                    return;
                }
                mesh.bind();
                mesh.draw(modelView, RenderSystem.getProjectionMatrix(), shader);
            } finally {
                VertexBuffer.unbind();
                LAYER.endDrawing();
            }
    }

    public static void renderItem(net.minecraft.item.ItemStack stack, net.minecraft.item.ModelTransformationMode mode,
                                  MatrixStack matrices, VertexConsumerProvider consumers, int light, int overlay) {
        matrices.push();
        try {
            // The item renderer has already shifted the model origin by -0.5.
            matrices.translate(0.5, 0.5, 0.5);
            matrices.scale(0.38f, 0.38f, 0.38f);
            matrices.translate(-0.5, -1.3, -0.5);
            drawModel(matrices, consumers, light);
        } finally { matrices.pop(); }
    }

    private static VertexBuffer mesh(int light) {
        VertexBuffer cached = CACHE.get(light);
        if (cached != null) return cached;
        try (BufferAllocator allocator = new BufferAllocator(1 << 20)) {
            BufferBuilder builder = new BufferBuilder(allocator, LAYER.getDrawMode(), LAYER.getVertexFormat());
            emit(new MatrixStack(), builder, light);
            var data = builder.endNullable();
            if (data == null) return null;
            VertexBuffer buffer = new VertexBuffer(GlUsage.STATIC_WRITE);
            try {
                buffer.bind();
                buffer.upload(data);
            } catch (RuntimeException exception) {
                buffer.close();
                throw exception;
            } finally { VertexBuffer.unbind(); }
            CACHE.put(light, buffer);
            if (CACHE.size() > 16) {
                Integer eldest = CACHE.keySet().iterator().next();
                CACHE.remove(eldest).close();
            }
            return buffer;
        }
    }

    private static void emit(MatrixStack matrices, VertexConsumer target, int light) {
        if (head == null) head = SkullBlockEntityRenderer.getModels(MinecraftClient.getInstance().getEntityModelLoader())
                .get(SkullBlock.Type.PLAYER);
        AtlasConsumer atlas = new AtlasConsumer(target);
        VertexConsumerProvider provider = layer -> atlas;
        for (var part : CompositeModelData.parts()) {
            atlas.tile = part.texture();
            matrices.push();
            matrices.multiplyPositionMatrix(part.itemTransform());
            SkullBlockEntityRenderer.renderSkull(null, 180, 0, matrices, provider, light, head, LAYER);
            matrices.pop();
        }
    }

    /** Maps the vanilla player-head UVs into a 8 by 4 skin atlas. */
    static final class AtlasConsumer implements VertexConsumer {
        private final VertexConsumer target;
        int tile;
        AtlasConsumer(VertexConsumer target) { this.target = target; }
        @Override public VertexConsumer vertex(float x, float y, float z) { target.vertex(x, y, z); return this; }
        @Override public VertexConsumer color(int r, int g, int b, int a) { target.color(r, g, b, a); return this; }
        @Override public VertexConsumer texture(float u, float v) {
            target.texture((u + tile % 8) / 8.0f, (v + tile / 8) / 4.0f);
            return this;
        }
        @Override public VertexConsumer overlay(int u, int v) { target.overlay(u, v); return this; }
        @Override public VertexConsumer light(int u, int v) { target.light(u, v); return this; }
        @Override public VertexConsumer normal(float x, float y, float z) { target.normal(x, y, z); return this; }
    }

    public static void clear() {
        for (VertexBuffer buffer : CACHE.values()) buffer.close();
        CACHE.clear();
        head = null;
        cacheFailed = false;
    }
}
