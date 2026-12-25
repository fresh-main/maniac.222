package com.maniac.mod.block;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.EmptyBlockView;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Geometry and approximate collision for the second imported summon model. */
public final class CompositeModel2Data {
    public record BlockPart(BlockState state, Matrix4f transform) {}
    public record HeadPart(int texture, Matrix4f transform) {}
    private record Parts(List<BlockPart> blocks, List<HeadPart> heads) {}
    private static final float PI = (float) Math.PI;
    private static Parts parts;
    private static final Map<Direction, Map<BlockPos, VoxelShape>> SHAPES = new EnumMap<>(Direction.class);

    private CompositeModel2Data() {}

    private static synchronized Parts parts() {
        if (parts != null) return parts;
        try (var stream = CompositeModel2Data.class.getResourceAsStream("/assets/maniac/composite_model_2.json")) {
            if (stream == null) throw new IllegalStateException("Missing second composite model");
            var root = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
            List<BlockPart> blocks = new ArrayList<>();
            List<HeadPart> heads = new ArrayList<>();
            for (var entry : root.getAsJsonArray("blocks")) {
                var part = entry.getAsJsonObject();
                BlockState state = BlockState.CODEC.parse(JsonOps.INSTANCE, part.get("state"))
                        .getOrThrow(message -> new IllegalStateException("Invalid imported block state: " + message));
                blocks.add(new BlockPart(state, new Matrix4f().translation(3, 0.34f - 6 / 16f, 2).mul(matrix(part.getAsJsonArray("matrix")))));
            }
            for (var entry : root.getAsJsonArray("heads")) {
                var part = entry.getAsJsonObject();
                Matrix4f transform = new Matrix4f().translation(3, 0.34f - 6 / 16f, 2)
                        .mul(matrix(part.getAsJsonArray("matrix"))).rotateY(PI).translate(-0.5f, -0.5f, -0.5f);
                heads.add(new HeadPart(part.get("texture").getAsInt(), transform));
            }
            parts = new Parts(List.copyOf(blocks), List.copyOf(heads));
            return parts;
        } catch (Exception e) {
            throw new IllegalStateException("Cannot read second composite model", e);
        }
    }

    private static Matrix4f matrix(com.google.gson.JsonArray values) {
        float[] m = new float[16];
        for (int i = 0; i < 16; i++) m[i] = values.get(i).getAsFloat();
        return new Matrix4f().set(m).transpose();
    }

    public static List<BlockPart> blocks() { return parts().blocks(); }
    public static List<HeadPart> heads() { return parts().heads(); }

    public static Matrix4f orientation(Direction facing) {
        float angle = switch (facing) {
            case EAST -> -PI / 2;
            case SOUTH -> PI;
            case WEST -> PI / 2;
            default -> 0;
        };
        return new Matrix4f().translation(0.5f, 0, 0.5f).rotateY(angle).translate(-0.5f, 0, -0.5f);
    }

    public static synchronized Map<BlockPos, VoxelShape> shapes(Direction facing) {
        return SHAPES.computeIfAbsent(facing, CompositeModel2Data::buildShapes);
    }

    private static Map<BlockPos, VoxelShape> buildShapes(Direction facing) {
        // Eight subdivisions per block. Rotated parts use their enclosing boxes.
        final int resolution = 8, radius = 4, side = 9 * resolution, height = 4 * resolution;
        boolean[][][] filled = new boolean[side][height][side];
        Matrix4f rotation = orientation(facing);
        for (BlockPart part : blocks()) {
            var shape = part.state().getOutlineShape(EmptyBlockView.INSTANCE, BlockPos.ORIGIN);
            Matrix4f transform = new Matrix4f(rotation).mul(part.transform());
            for (var box : shape.getBoundingBoxes())
                fill(filled, transform, box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ);
        }
        for (HeadPart part : heads()) {
            Matrix4f transform = new Matrix4f(rotation).mul(part.transform())
                    .translate(0.5f, 0, 0.5f).scale(-1, -1, 1).rotateY(PI);
            fill(filled, transform, -0.265625, -0.515625, -0.265625, 0.265625, 0.015625, 0.265625);
        }
        Map<BlockPos, VoxelShape> result = new LinkedHashMap<>();
        for (int dx = -radius; dx <= radius; dx++) for (int dz = -radius; dz <= radius; dz++)
            for (int dy = -1; dy < 3; dy++) {
                List<VoxelShape> boxes = new ArrayList<>();
                int ox = (dx + radius) * resolution, oy = (dy + 1) * resolution, oz = (dz + radius) * resolution;
                for (int y = 0; y < resolution; y++) for (int z = 0; z < resolution; z++)
                    for (int x = 0; x < resolution; x++) {
                        if (!filled[ox+x][oy+y][oz+z]) continue;
                        int ex = x+1, ez = z+1, ey = y+1;
                        while (ex < resolution && filled[ox+ex][oy+y][oz+z]) ex++;
                        outerZ: while (ez < resolution) {
                            for (int xx=x; xx<ex; xx++) if (!filled[ox+xx][oy+y][oz+ez]) break outerZ;
                            ez++;
                        }
                        outerY: while (ey < resolution) {
                            for (int xx=x; xx<ex; xx++) for (int zz=z; zz<ez; zz++)
                                if (!filled[ox+xx][oy+ey][oz+zz]) break outerY;
                            ey++;
                        }
                        for (int xx=x; xx<ex; xx++) for (int yy=y; yy<ey; yy++)
                            for (int zz=z; zz<ez; zz++) filled[ox+xx][oy+yy][oz+zz] = false;
                        boxes.add(VoxelShapes.cuboid(x/8.0, y/8.0, z/8.0, ex/8.0, ey/8.0, ez/8.0));
                    }
                if (!boxes.isEmpty()) result.put(new BlockPos(dx, dy, dz),
                        VoxelShapes.union(boxes.getFirst(), boxes.subList(1, boxes.size()).toArray(VoxelShape[]::new)));
            }
        result.putIfAbsent(BlockPos.ORIGIN, VoxelShapes.empty());
        return Map.copyOf(result);
    }

    private static void fill(boolean[][][] grid, Matrix4f matrix, double x0, double y0, double z0,
                             double x1, double y1, double z1) {
        Vector3f min = new Vector3f(Float.POSITIVE_INFINITY), max = new Vector3f(Float.NEGATIVE_INFINITY);
        for (double x : new double[]{x0,x1}) for (double y : new double[]{y0,y1}) for (double z : new double[]{z0,z1}) {
            Vector3f p = matrix.transformPosition((float)x, (float)y, (float)z, new Vector3f());
            min.min(p); max.max(p);
        }
        int ax = Math.max(0, (int)Math.floor(min.x*8 + 32 + 0.0001));
        int ay = Math.max(0, (int)Math.floor(min.y*8 + 8 + 0.0001));
        int az = Math.max(0, (int)Math.floor(min.z*8 + 32 + 0.0001));
        int bx = Math.min(72, (int)Math.ceil(max.x*8 + 32 - 0.0001));
        int by = Math.min(32, (int)Math.ceil(max.y*8 + 8 - 0.0001));
        int bz = Math.min(72, (int)Math.ceil(max.z*8 + 32 - 0.0001));
        for (int x=ax; x<bx; x++) for (int y=ay; y<by; y++) for (int z=az; z<bz; z++) grid[x][y][z] = true;
    }
}
