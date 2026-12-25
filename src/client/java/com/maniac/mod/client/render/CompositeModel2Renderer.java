package com.maniac.mod.client.render;

import com.maniac.mod.block.CompositeModel2Block;
import com.maniac.mod.block.CompositeModel2BlockEntity;
import com.maniac.mod.block.CompositeModel2Data;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.block.SkullBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.GlUsage;
import net.minecraft.client.gl.VertexBuffer;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.block.entity.BlockEntityRenderer;
import net.minecraft.client.render.block.entity.SkullBlockEntityModel;
import net.minecraft.client.render.block.entity.SkullBlockEntityRenderer;
import net.minecraft.client.texture.SpriteAtlasTexture;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ModelTransformationMode;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix4f;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.LinkedHashMap;
import java.util.Map;

/** Two cached meshes: vanilla block-atlas geometry and imported player heads. */
public final class CompositeModel2Renderer implements BlockEntityRenderer<CompositeModel2BlockEntity> {
    private static final Logger LOGGER = LoggerFactory.getLogger("maniac/composite-model-2");
    private static final RenderLayer BLOCKS = RenderLayer.getEntityCutoutNoCull(SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE);
    private static final RenderLayer HEADS = RenderLayer.getEntityTranslucent(Identifier.of("maniac", "textures/block/composite_model_2.png"));
    private record Mesh(VertexBuffer blocks, VertexBuffer heads) {
        void close() { blocks.close(); heads.close(); }
    }
    private static final Map<Integer, Mesh> CACHE = new LinkedHashMap<>(8, 0.75f, true);
    private static SkullBlockEntityModel head;
    private static boolean cacheFailed;

    @Override public boolean rendersOutsideBoundingBox(CompositeModel2BlockEntity entity) { return true; }
    @Override public void render(CompositeModel2BlockEntity entity, float delta, MatrixStack matrices,
                                 VertexConsumerProvider consumers, int light, int overlay) {
        float angle = switch (entity.getCachedState().get(CompositeModel2Block.FACING)) {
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
        Mesh mesh = null;
        if (!cacheFailed) {
            try { mesh = mesh(light); }
            catch (RuntimeException exception) {
                cacheFailed = true;
                LOGGER.warn("Could not cache the second composite model", exception);
            }
        }
        if (mesh == null) {
            emitBlocks(matrices, consumers, light);
            emitHeads(matrices, consumers, light);
            return;
        }
        Matrix4f view = new Matrix4f(RenderSystem.getModelViewMatrix()).mul(matrices.peek().getPositionMatrix());
        drawBuffer(mesh.blocks(), BLOCKS, view);
        drawBuffer(mesh.heads(), HEADS, view);
    }

    private static void drawBuffer(VertexBuffer buffer, RenderLayer layer, Matrix4f view) {
        layer.startDrawing();
        try {
            var shader = RenderSystem.getShader();
            if (shader == null) return;
            buffer.bind();
            buffer.draw(view, RenderSystem.getProjectionMatrix(), shader);
        } finally {
            VertexBuffer.unbind();
            layer.endDrawing();
        }
    }

    private static Mesh mesh(int light) {
        Mesh cached = CACHE.get(light);
        if (cached != null) return cached;
        VertexBuffer blocks = null;
        try (BufferAllocator allocator = new BufferAllocator(1 << 20)) {
            BufferBuilder builder = new BufferBuilder(allocator, BLOCKS.getDrawMode(), BLOCKS.getVertexFormat());
            emitBlocks(new MatrixStack(), layer -> builder, light);
            blocks = upload(builder);
            BufferBuilder heads = new BufferBuilder(allocator, HEADS.getDrawMode(), HEADS.getVertexFormat());
            emitHeads(new MatrixStack(), layer -> heads, light);
            VertexBuffer headBuffer = upload(heads);
            Mesh mesh = new Mesh(blocks, headBuffer);
            CACHE.put(light, mesh);
            if (CACHE.size() > 8) CACHE.remove(CACHE.keySet().iterator().next()).close();
            return mesh;
        } catch (RuntimeException exception) {
            if (blocks != null) blocks.close();
            throw exception;
        }
    }

    private static VertexBuffer upload(BufferBuilder builder) {
        var data = builder.end();
        VertexBuffer buffer = new VertexBuffer(GlUsage.STATIC_WRITE);
        try {
            buffer.bind();
            buffer.upload(data);
            return buffer;
        } catch (RuntimeException exception) {
            buffer.close();
            throw exception;
        } finally { VertexBuffer.unbind(); }
    }

    private static void emitBlocks(MatrixStack matrices, VertexConsumerProvider consumers, int light) {
        var renderer = MinecraftClient.getInstance().getBlockRenderManager();
        for (var part : CompositeModel2Data.blocks()) {
            matrices.push();
            matrices.multiplyPositionMatrix(part.transform());
            renderer.renderBlockAsEntity(part.state(), matrices, consumers, light, OverlayTexture.DEFAULT_UV);
            matrices.pop();
        }
    }

    private static void emitHeads(MatrixStack matrices, VertexConsumerProvider consumers, int light) {
        if (head == null) head = SkullBlockEntityRenderer.getModels(MinecraftClient.getInstance().getEntityModelLoader())
                .get(SkullBlock.Type.PLAYER);
        var atlas = new CompositeModelRenderer.AtlasConsumer(consumers.getBuffer(HEADS));
        VertexConsumerProvider provider = layer -> atlas;
        for (var part : CompositeModel2Data.heads()) {
            atlas.tile = part.texture();
            matrices.push();
            matrices.multiplyPositionMatrix(part.transform());
            SkullBlockEntityRenderer.renderSkull(null, 180, 0, matrices, provider, light, head, HEADS);
            matrices.pop();
        }
    }

    public static void renderItem(ItemStack stack, ModelTransformationMode mode, MatrixStack matrices,
                                  VertexConsumerProvider consumers, int light, int overlay) {
        matrices.push();
        try {
            matrices.translate(0.5, 0.5, 0.5);
            matrices.scale(0.12f, 0.12f, 0.12f);
            matrices.translate(-0.5, -1.45, -0.5);
            draw(matrices, consumers, light);
        } finally { matrices.pop(); }
    }

    public static void clear() {
        CACHE.values().forEach(Mesh::close);
        CACHE.clear();
        head = null;
        cacheFailed = false;
    }
}
