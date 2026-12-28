package com.maniac.mod.location.christmas_factory;

import com.maniac.mod.game.Ents;
import com.maniac.mod.game.Game;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.decoration.Brightness;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ModelTransformationMode;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.UUID;

/** The cabin panel and its moving screen, keys and captions. */
final class FactoryElevatorPanel {
    private static final float WIDTH = 0.95f, HEIGHT = 1.65f, DEPTH = 0.35f;
    private final FactoryElevator elevator;
    private Vec3d center, right, front;
    private float yaw;
    private UUID screen;
    private String screenText;

    FactoryElevatorPanel(FactoryElevator elevator) {
        this.elevator = elevator;
    }

    /** Returns false for an absent or invalid placement, allowing the old buttons to be used. */
    boolean spawn(ServerWorld world) {
        String setting = elevator.g.cfg.factoryElevatorPanel;
        if (setting == null || setting.isBlank()) return false;
        String[] parts = setting.split(",");
        if (parts.length != 4) return false;
        try {
            double x = Double.parseDouble(parts[0]), y = Double.parseDouble(parts[1]), z = Double.parseDouble(parts[2]);
            float playerYaw = Float.parseFloat(parts[3]);
            if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z) || !Float.isFinite(playerYaw)) return false;
            center = new Vec3d(x, y + elevator.currentY - FactoryElevator.floorHeight(0), z);
            double angle = Math.toRadians(playerYaw);
            right = new Vec3d(Math.cos(angle), 0, Math.sin(angle));
            front = new Vec3d(-Math.sin(angle), 0, Math.cos(angle));
            yaw = playerYaw;
        } catch (NumberFormatException ignored) {
            return false;
        }
        var body = Ents.display(world, center.add(0, 0, 4 / 16.0), elevator.g.model("elevator_panel"), ModelTransformationMode.FIXED,
                yaw, null, new Quaternionf(), new Vector3f(WIDTH, HEIGHT, DEPTH));
        if (body != null) elevator.buttonDecorations.add(body.getUuid());
        var indicator = text(world, point(8, 13.2, 10.8).add(0, 0, 4 / 16.0), Text.empty(), 0.75f, 0xD6EEFF);
        if (indicator != null) {
            screen = indicator.getUuid();
            updateScreen(world);
        }
        for (int i = 0; i < elevator.floors.length; i++) {
            if (i != 3 || elevator.unlockedFloors.contains(3)) spawnKey(world, i);
        }
        return true;
    }

    private Vec3d point(double x, double y, double z) {
        return center.add(right.multiply((x - 8) * WIDTH / 16.0))
                .add(0, (y - 8) * HEIGHT / 16.0, 0)
                .add(front.multiply((z - 8) * DEPTH / 16.0));
    }

    void spawnKey(ServerWorld world, int index) {
        if (center == null || elevator.buttonsInside.containsKey(index)) return;
        double x = index == 4 ? 8 : index % 2 == 0 ? 4.5 : 11.5;
        double y = index < 2 ? 8.7 : index < 4 ? 5.5 : 2.3;
        Vec3d key = point(x, y, 10.4).add(0, 0, 3 / 16.0);
        var hit = Ents.interaction(world, key.add(0, -0.15, 0), 0.25f, 0.28f);
        if (hit == null) return;
        elevator.buttonsInside.put(index, hit.getUuid());
        elevator.g.objs.put(hit.getUuid(), new Game.Obj("elevator_button_" + index, ItemStack.EMPTY, null, null));
        var model = Ents.display(world, key, elevator.g.model("elevator_panel_key_" + index),
                ModelTransformationMode.FIXED, yaw, null, new Quaternionf(), new Vector3f(0.19f, 0.19f, 0.16f));
        if (model != null) elevator.buttonDecorations.add(model.getUuid());
        text(world, point(x, y - 1.35, 11.4).add(0, 0, 3 / 16.0), Text.literal(elevator.floors[index].name()), 0.20f, 0x262B40);
    }

    private DisplayEntity.TextDisplayEntity text(ServerWorld world, Vec3d pos, Text value, float scale, int color) {
        var label = EntityType.TEXT_DISPLAY.create(world, SpawnReason.COMMAND);
        if (label == null) return null;
        // Text displays face their local -Z axis.
        label.refreshPositionAndAngles(pos.x, pos.y, pos.z, yaw + 180, 0);
        label.setBillboardMode(DisplayEntity.BillboardMode.FIXED);
        label.setBrightness(Brightness.FULL);
        label.setBackground(0);
        label.setDisplayFlags((byte) 0);
        label.setText(value.copy().styled(style -> style.withColor(color)));
        label.setTransformation(new AffineTransformation(new Vector3f(), new Quaternionf(),
                new Vector3f(scale), new Quaternionf()));
        label.addCommandTag(Ents.TAG);
        world.spawnEntity(label);
        elevator.buttonDecorations.add(label.getUuid());
        return label;
    }

    void updateScreen(ServerWorld world) {
        if (screen == null) return;
        int nearest = 0;
        for (int i = 1; i < elevator.floors.length; i++) {
            if (Math.abs(elevator.floors[i].y() - elevator.currentY)
                    < Math.abs(elevator.floors[nearest].y() - elevator.currentY)) nearest = i;
        }
        String floor = nearest == 3 ? "?" : Integer.toString(nearest);
        String arrow = elevator.moving ? (elevator.targetY > elevator.currentY ? "  ↑" : "  ↓") : "  ·";
        String value = floor + arrow;
        if (value.equals(screenText)) return;
        if (world.getEntity(screen) instanceof DisplayEntity.TextDisplayEntity label) {
            label.setText(Text.literal(value).styled(style -> style.withColor(0xD6EEFF)));
            screenText = value;
        }
    }
}
