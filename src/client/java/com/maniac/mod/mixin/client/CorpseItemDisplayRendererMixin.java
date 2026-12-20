package com.maniac.mod.mixin.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.DisplayEntityRenderer;
import net.minecraft.client.render.entity.state.ItemDisplayEntityRenderState;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.random.Random;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import java.util.UUID;

@Mixin(DisplayEntityRenderer.ItemDisplayEntityRenderer.class)
public abstract class CorpseItemDisplayRendererMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void maniac$renderCorpse(ItemDisplayEntityRenderState state, MatrixStack matrices,
                                     VertexConsumerProvider consumers, int light, float tickDelta,
                                     CallbackInfo ci) {
        if (state.data == null || state.model == null) return;
        ItemStack stack = state.data.itemStack();
        NbtCompound custom = stack.get(DataComponentTypes.CUSTOM_DATA) == null
                ? null : stack.get(DataComponentTypes.CUSTOM_DATA).copyNbt();
        if (custom == null || !custom.contains("corpse_owner")) return;
        UUID owner;
        try { owner = UUID.fromString(custom.getString("corpse_owner")); }
        catch (IllegalArgumentException ex) { return; }
        MinecraftClient client = MinecraftClient.getInstance();
        ClientPlayNetworkHandler network = client.getNetworkHandler();
        PlayerListEntry entry = network == null ? null : network.getPlayerListEntry(owner);
        if (entry == null) return;

        matrices.push();
        matrices.multiply(RotationAxis.POSITIVE_Y.rotation((float) Math.PI));
        state.model.getTransformation().getTransformation(state.data.itemTransform()).apply(false, matrices);
        VertexConsumer vertices = consumers.getBuffer(RenderLayer.getEntityCutoutNoCull(entry.getSkinTextures().texture()));
        Random random = Random.create(42L);
        renderQuads(state.model.getQuads(null, null, random), matrices, vertices, light);
        for (Direction direction : Direction.values())
            renderQuads(state.model.getQuads(null, direction, random), matrices, vertices, light);
        matrices.pop();
        ci.cancel();
    }

    private static void renderQuads(List<BakedQuad> quads, MatrixStack matrices, VertexConsumer target, int light) {
        for (BakedQuad quad : quads) renderQuad(quad, matrices, target, light);
    }

    private static void renderQuad(BakedQuad quad, MatrixStack matrices, VertexConsumer target, int light) {
        int[] data = quad.getVertexData();
        Sprite sprite = quad.getSprite();
        float minU = sprite.getMinU(), maxU = sprite.getMaxU();
        float minV = sprite.getMinV(), maxV = sprite.getMaxV();
        Direction face = quad.getFace();
        for (int i = 0; i < data.length / 8; i++) {
            int offset = i * 8;
            float x = Float.intBitsToFloat(data[offset]);
            float y = Float.intBitsToFloat(data[offset + 1]);
            float z = Float.intBitsToFloat(data[offset + 2]);
            int color = data[offset + 3];
            float u = (Float.intBitsToFloat(data[offset + 4]) - minU) / (maxU - minU);
            float v = (Float.intBitsToFloat(data[offset + 5]) - minV) / (maxV - minV);
            int vertexLight = data[offset + 6];
            target.vertex(matrices.peek(), x, y, z)
                    .color(color >> 16 & 255, color >> 8 & 255, color & 255, color >>> 24)
                    .texture(u, v).overlay(0)
                    .light(vertexLight == 0 ? light : vertexLight)
                    .normal(matrices.peek(), face.getOffsetX(), face.getOffsetY(), face.getOffsetZ());
        }
    }
}
