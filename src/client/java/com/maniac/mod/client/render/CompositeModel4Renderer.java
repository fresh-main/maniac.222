package com.maniac.mod.client.render;

import com.maniac.mod.block.CompositeModel4Block;
import com.maniac.mod.block.CompositeModel4BlockEntity;
import com.maniac.mod.block.CompositeModel4Data;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.GlUsage;
import net.minecraft.client.gl.VertexBuffer;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.block.entity.BlockEntityRenderer;
import net.minecraft.client.texture.SpriteAtlasTexture;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ModelTransformationMode;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix4f;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.LinkedHashMap;
import java.util.Map;

/** Cached vanilla block-atlas mesh for the fourth imported summon model. */
public final class CompositeModel4Renderer implements BlockEntityRenderer<CompositeModel4BlockEntity> {
    private static final Logger LOGGER = LoggerFactory.getLogger("maniac/composite-model-4");
    private static final RenderLayer BLOCKS = RenderLayer.getEntityCutoutNoCull(SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE);
    private static final Map<Integer, VertexBuffer> CACHE = new LinkedHashMap<>(16, 0.75f, true);
    private static boolean cacheFailed;

    @Override public boolean rendersOutsideBoundingBox(CompositeModel4BlockEntity entity) { return true; }
    @Override public void render(CompositeModel4BlockEntity entity, float delta, MatrixStack matrices,
                                 VertexConsumerProvider consumers, int light, int overlay) {
        float angle = switch (entity.getCachedState().get(CompositeModel4Block.FACING)) {
            case EAST -> -90;
            case SOUTH -> 180;
            case WEST -> 90;
            default -> 0;
        };
        matrices.push();
        try {
            matrices.translate(0.5, 0, 0.5);
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(angle));
            matrices.translate(-0.5, 0, -0.5);
            draw(matrices, consumers, light);
        } finally { matrices.pop(); }
    }

    private static void draw(MatrixStack matrices, VertexConsumerProvider consumers, int light) {
        VertexBuffer mesh = null;
        if (!cacheFailed) {
            try { mesh = mesh(light); }
            catch (RuntimeException exception) {
                cacheFailed = true;
                LOGGER.warn("Could not cache the fourth composite model", exception);
            }
        }
        if (mesh == null) {
            emit(matrices, consumers, light);
            return;
        }
        Matrix4f view = new Matrix4f(RenderSystem.getModelViewMatrix()).mul(matrices.peek().getPositionMatrix());
        BLOCKS.startDrawing();
        try {
            var shader = RenderSystem.getShader();
            if (shader == null) return;
            mesh.bind();
            mesh.draw(view, RenderSystem.getProjectionMatrix(), shader);
        } finally {
            VertexBuffer.unbind();
            BLOCKS.endDrawing();
        }
    }

    private static VertexBuffer mesh(int light) {
        VertexBuffer cached = CACHE.get(light);
        if (cached != null) return cached;
        try (BufferAllocator allocator = new BufferAllocator(1 << 20)) {
            BufferBuilder builder = new BufferBuilder(allocator, BLOCKS.getDrawMode(), BLOCKS.getVertexFormat());
            emit(new MatrixStack(), layer -> builder, light);
            var data = builder.end();
            VertexBuffer buffer = new VertexBuffer(GlUsage.STATIC_WRITE);
            try {
                buffer.bind();
                buffer.upload(data);
            } catch (RuntimeException exception) {
                buffer.close();
                throw exception;
            } finally { VertexBuffer.unbind(); }
            CACHE.put(light, buffer);
            if (CACHE.size() > 16) CACHE.remove(CACHE.keySet().iterator().next()).close();
            return buffer;
        }
    }

    private static void emit(MatrixStack matrices, VertexConsumerProvider consumers, int light) {
        var renderer = MinecraftClient.getInstance().getBlockRenderManager();
        for (var part : CompositeModel4Data.blocks()) {
            matrices.push();
            matrices.multiplyPositionMatrix(part.transform());
            renderer.renderBlockAsEntity(part.state(), matrices, consumers, light, OverlayTexture.DEFAULT_UV);
            matrices.pop();
        }
    }

    public static void renderItem(ItemStack stack, ModelTransformationMode mode, MatrixStack matrices,
                                  VertexConsumerProvider consumers, int light, int overlay) {
        matrices.push();
        try {
            matrices.translate(0.5, 0.5, 0.5);
            matrices.scale(0.3f, 0.3f, 0.3f);
            matrices.translate(-0.5, -1.5, -0.5);
            draw(matrices, consumers, light);
        } finally { matrices.pop(); }
    }

    public static void clear() {
        CACHE.values().forEach(VertexBuffer::close);
        CACHE.clear();
        cacheFailed = false;
    }
}
