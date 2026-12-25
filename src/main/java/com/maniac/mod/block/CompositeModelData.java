package com.maniac.mod.block;

import com.google.gson.JsonParser;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Shared geometry imported from the display transformations in the loot table. */
public final class CompositeModelData {
    public record Part(int texture, Matrix4f itemTransform) {}
    private static final float PI = (float) Math.PI;
    private static final List<Part> PARTS = load();
    private static final Map<Direction, VoxelShape[]> SHAPES = new EnumMap<>(Direction.class);

    private CompositeModelData() {}

    public static List<Part> parts() { return PARTS; }

    private static List<Part> load() {
        try (var stream = CompositeModelData.class.getResourceAsStream("/assets/maniac/composite_model.json")) {
            if (stream == null) throw new IllegalStateException("Missing composite model data");
            var root = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
            List<Part> parts = new ArrayList<>();
            for (var entry : root.getAsJsonArray("parts")) {
                var part = entry.getAsJsonObject();
                var values = part.getAsJsonArray("matrix");
                float[] m = new float[16];
                for (int i = 0; i < 16; i++) m[i] = values.get(i).getAsFloat();
                // Display matrices in the loot table are written in row-major order.
                Matrix4f source = new Matrix4f().set(m).transpose();
                Matrix4f transform = new Matrix4f().translation(1, 0, 0).rotateY(PI)
                        .mul(source).rotateY(PI).translate(-0.5f, -0.5f, -0.5f);
                parts.add(new Part(part.get("texture").getAsInt(), transform));
            }
            return List.copyOf(parts);
        } catch (Exception e) {
            throw new IllegalStateException("Cannot read composite model", e);
        }
    }

    /** Rotation about the centre of the base block. */
    public static Matrix4f orientation(Direction facing) {
        float angle = switch (facing) {
            case EAST -> -PI / 2;
            case SOUTH -> PI;
            case WEST -> PI / 2;
            default -> 0;
        };
        return new Matrix4f().translation(0.5f, 0, 0.5f).rotateY(angle).translate(-0.5f, 0, -0.5f);
    }

    public static VoxelShape shape(Direction facing, int level) {
        synchronized (SHAPES) {
            return SHAPES.computeIfAbsent(facing, CompositeModelData::buildShapes)[level];
        }
    }

    private static VoxelShape[] buildShapes(Direction facing) {
        // Quantize the transformed head bounds to sixteenths. The tiny hat overhang
        // is clipped to the block column so adjacent blocks remain available.
        boolean[][][] filled = new boolean[16][48][16];
        for (Part part : PARTS) {
            Matrix4f head = orientation(facing).mul(part.itemTransform())
                    .translate(0.5f, 0, 0.5f).scale(-1, -1, 1).rotateY(PI);
            Vector3f min = new Vector3f(Float.POSITIVE_INFINITY);
            Vector3f max = new Vector3f(Float.NEGATIVE_INFINITY);
            for (float x : new float[]{-0.265625f, 0.265625f})
                for (float y : new float[]{-0.515625f, 0.015625f})
                    for (float z : new float[]{-0.265625f, 0.265625f}) {
                        Vector3f p = head.transformPosition(x, y, z, new Vector3f());
                        min.min(p);
                        max.max(p);
                    }
            int x0 = Math.max(0, (int) Math.floor(min.x * 16 + 0.0001));
            int y0 = Math.max(0, (int) Math.floor(min.y * 16 + 0.0001));
            int z0 = Math.max(0, (int) Math.floor(min.z * 16 + 0.0001));
            int x1 = Math.min(16, (int) Math.ceil(max.x * 16 - 0.0001));
            int y1 = Math.min(48, (int) Math.ceil(max.y * 16 - 0.0001));
            int z1 = Math.min(16, (int) Math.ceil(max.z * 16 - 0.0001));
            for (int x = x0; x < x1; x++) for (int y = y0; y < y1; y++)
                for (int z = z0; z < z1; z++) filled[x][y][z] = true;
        }
        VoxelShape[] result = new VoxelShape[3];
        for (int level = 0; level < 3; level++) {
            List<VoxelShape> boxes = new ArrayList<>();
            int bottom = level * 16, top = bottom + 16;
            for (int y = bottom; y < top; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                if (!filled[x][y][z]) continue;
                int ex = x + 1, ez = z + 1, ey = y + 1;
                while (ex < 16 && filled[ex][y][z]) ex++;
                outerZ: while (ez < 16) {
                    for (int xx = x; xx < ex; xx++) if (!filled[xx][y][ez]) break outerZ;
                    ez++;
                }
                outerY: while (ey < top) {
                    for (int xx = x; xx < ex; xx++) for (int zz = z; zz < ez; zz++)
                        if (!filled[xx][ey][zz]) break outerY;
                    ey++;
                }
                for (int xx = x; xx < ex; xx++) for (int yy = y; yy < ey; yy++)
                    for (int zz = z; zz < ez; zz++) filled[xx][yy][zz] = false;
                boxes.add(VoxelShapes.cuboid(x / 16.0, (y - bottom) / 16.0, z / 16.0,
                        ex / 16.0, (ey - bottom) / 16.0, ez / 16.0));
            }
            result[level] = boxes.isEmpty() ? VoxelShapes.empty()
                    : VoxelShapes.union(boxes.getFirst(), boxes.subList(1, boxes.size()).toArray(VoxelShape[]::new));
        }
        return result;
    }
}
