package com.maniac.mod.location.christmas_factory;

import com.maniac.mod.game.Ents;
import com.maniac.mod.game.Game;
import com.maniac.mod.game.Items;
import net.minecraft.block.*;
import net.minecraft.block.enums.WallShape;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.entity.decoration.InteractionEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.block.enums.SlabType;
import net.minecraft.block.WallBlock;
import org.joml.Vector3f;

import java.util.*;

public class FactoryElevator {
    final Game g;
    Floor[] floors;
    double currentY;
    double targetY;
    boolean moving;
    int currentFloorIndex;
    Set<Integer> unlockedFloors;
    List<UUID> playersInside;
    Map<Integer, UUID> buttonsInside;
    int genA, genB;
    CabinBounds[] bounds;
    int minX =-146;
    int maxX =-145;
    int minZ = -18;
    int maxZ = -15;
    List<UUID> cabinSlabs = new ArrayList<>();
    final List<UUID> buttonDecorations = new ArrayList<>();
    private FactoryElevatorPanel panel;
    public static int floorHeight(int index) {
        return new int[]{6, 14, 23, 30, 37}[index];
    }
    public record Floor(String name, int y, BlockPos callButtonOutside) {
    }
    public record CabinBounds(int minX,int maxX,int minZ,int maxZ,int height )
    {
    }
    public FactoryElevator(Game g){
        this.g = g;
        moving = false;
        targetY = 6;
        currentY = 6;
        currentFloorIndex = 0;
        unlockedFloors = new HashSet<>();
        playersInside = new ArrayList<>();
        buttonsInside = new HashMap<>();
        genA = genB = 0;
        floors = new Floor[5];
        floors[0] = new Floor("подвал", 6, new BlockPos(-143, 7, -18));
        floors[1] = new Floor("первый этаж", 14, new BlockPos(-143, 15, -18));
        floors[2] = new Floor("второй этаж", 23, new BlockPos(-143, 24, -18));
        floors[3] = new Floor("???", 30, new BlockPos(-143, 31, -18));
        floors[4] = new Floor("чердак", 38, new BlockPos(-143, 39, -18));
        bounds = new CabinBounds[1];
        bounds[0] = new CabinBounds(-146, -145, -18, -15, 3);
    }
    public void spawnButtons(ServerWorld w) {
        FactoryElevatorPanel configuredPanel = new FactoryElevatorPanel(this);
        if (configuredPanel.spawn(w)) {
            panel = configuredPanel;
            return;
        }
        if (g.cfg.factoryElevatorButtons == null) return;
        for (int i = 0; i < floors.length; i++) {
            if (i != 3 || unlockedFloors.contains(3)) spawnButton(w, i);
        }
    }

    private void spawnButton(ServerWorld w, int index) {
        if (buttonsInside.containsKey(index) || g.cfg.factoryElevatorButtons == null) return;
        String setting = g.cfg.factoryElevatorButtons.get(Integer.toString(index));
        if (setting == null) return;
        String[] parts = setting.split(",");
        if (parts.length != 4) return;
        try {
            Vec3d center = new Vec3d(Double.parseDouble(parts[0]),
                    Double.parseDouble(parts[1]) + currentY - floorHeight(0), Double.parseDouble(parts[2]));
            float yaw = Float.parseFloat(parts[3]);
            var hit = Ents.interaction(w, center.add(0, -0.18, 0), 0.36f, 0.36f);
            if (hit == null) return;
            buttonsInside.put(index, hit.getUuid());
            g.objs.put(hit.getUuid(), new Game.Obj("elevator_button_" + index, ItemStack.EMPTY, null, null));
            var model = Ents.display(w, center, new ItemStack(net.minecraft.item.Items.STONE_BUTTON),
                    net.minecraft.item.ModelTransformationMode.FIXED, yaw, null, new org.joml.Quaternionf(), new Vector3f(0.55f));
            if (model != null) buttonDecorations.add(model.getUuid());
            var label = EntityType.TEXT_DISPLAY.create(w, SpawnReason.COMMAND);
            if (label != null) {
                label.refreshPositionAndAngles(center.x, center.y + 0.24, center.z, 0, 0);
                label.setText(net.minecraft.text.Text.literal(index + " · " + floors[index].name()));
                label.setBillboardMode(DisplayEntity.BillboardMode.CENTER);
                label.setTransformation(new net.minecraft.util.math.AffineTransformation(
                        new Vector3f(), new org.joml.Quaternionf(), new Vector3f(0.45f), new org.joml.Quaternionf()));
                label.addCommandTag(Ents.TAG);
                w.spawnEntity(label);
                buttonDecorations.add(label.getUuid());
            }
        } catch (NumberFormatException ignored) {}
    }

    public void unlockSecret(ServerWorld w) {
        if (unlockedFloors.add(3)) {
            if (panel != null) panel.spawnKey(w, 3);
            else spawnButton(w, 3);
        }
    }

    public boolean Generators()
    {
        return (genA >= 3 && genB >= 3);
    }
    public void reset(ServerWorld w)
    {
        double oldY = currentY;
        for (int i=0;i<floors.length;i++)
        {
            for(int x=minX;x<=maxX;x++) {
                for(int z=minZ;z<=maxZ;z++) {
                    w.setBlockState(new BlockPos(x, (floors[i].y() - 1), z), Blocks.AIR.getDefaultState());
                    w.setBlockState(new BlockPos(x, (floors[i].y() + 3), z), Blocks.AIR.getDefaultState());
                }
            }
        }
        moving = false;
        targetY = 6;
        currentY = 6;
        currentFloorIndex = 0;
        unlockedFloors.clear();
        playersInside.clear();
        for (UUID id : buttonsInside.values()) { Ents.kill(w, id); g.objs.remove(id); }
        buttonsInside.clear();
        genA = genB = 0;
        if (w.getBlockState(ChristmasFactory.GEN_A).isOf(Blocks.WATER_CAULDRON)) w.setBlockState(ChristmasFactory.GEN_A, Blocks.CAULDRON.getDefaultState());
        if (w.getBlockState(ChristmasFactory.GEN_B).isOf(Blocks.WATER_CAULDRON)) w.setBlockState(ChristmasFactory.GEN_B, Blocks.CAULDRON.getDefaultState());
        for (UUID id : buttonDecorations) Ents.kill(w, id);
        buttonDecorations.clear();
        panel = null;
        // Keep support for buttons placed manually with command tags.
        List<Entity> hiddenButtons = new ArrayList<>();
        for (Entity e : w.iterateEntities()) {
            for (String t : e.getCommandTags()) {
                if(!(e instanceof InteractionEntity)) continue;
                if (!t.startsWith("elevator_button_")) continue;
                UUID uuid = e.getUuid();
                try {
                    int i = Integer.parseInt(t.substring(16));
                    if (i == 3) { hiddenButtons.add(e); continue; }
                    if (i < 0 || i >= floors.length) continue;
                    buttonsInside.put(i, e.getUuid());
                } catch (NumberFormatException ignored) {
                }
                Game.Obj obj = new Game.Obj(t, ItemStack.EMPTY, null, null);
                g.objs.put(uuid, obj);
            }
        }
        hiddenButtons.forEach(Entity::discard);
        shiftEntities(w, 6 - oldY);
        for(int x=minX;x<=maxX;x++) {
            for(int z=minZ;z<=maxZ;z++) {
                w.setBlockState(new BlockPos(x, (int) (currentY - 1), z), Blocks.SMOOTH_QUARTZ_SLAB.getDefaultState().with(SlabBlock.TYPE, SlabType.TOP));
                w.setBlockState(new BlockPos(x, (int) (currentY + 3), z), Blocks.SMOOTH_QUARTZ_SLAB.getDefaultState().with(SlabBlock.TYPE, SlabType.TOP));
            }
        }
        setCabinSlabs(w, 0, false);
        for (Floor floor : floors) setDoorsAt(w, floor.y(), false);
    }

    public void callElevator(ServerWorld w, int floorIndex,ServerPlayerEntity p)
    {
        if (!Generators())  {
            g.notice(p, "Требуется заправка генераторов", 1);
            return;
        }
        if (floorIndex < 0 || floorIndex >= floors.length || moving == true) {
            g.notice(p, "Лифт уже едет", 1);
            return;
        }
        if (!unlockedFloors.contains(floorIndex)&&floorIndex == 3) return;
        if (currentFloorIndex == floorIndex) {
            setDoors(w, true);
            return;
        }
        targetY = floors[floorIndex].y;
        playersInside.clear();
        for (ServerPlayerEntity rider : w.getPlayers()) {
            if (isOnPlatform(rider, 0.65)) playersInside.add(rider.getUuid());
        }
        setDoors(w, false);
        for(int x=minX;x<=maxX;x++) {
            for(int z=minZ;z<=maxZ;z++) {
                w.setBlockState(new BlockPos(x, (int) (currentY - 1), z), Blocks.AIR.getDefaultState());
                w.setBlockState(new BlockPos(x, (int) (currentY + 3), z), Blocks.AIR.getDefaultState());
            }
        }
        setCabinSlabs(w, (int)currentY, true);
        moving = true;
        if (panel != null) panel.updateScreen(w);
        g.notice(p, "Лифт вызван", 0);
    }
    public void tick(ServerWorld w) {
        if (!moving) return;
        List<ServerPlayerEntity> riders = new ArrayList<>();
        for (ServerPlayerEntity p : w.getPlayers()) {
            boolean aboard = playersInside.contains(p.getUuid());
            if (p.isSpectator() || !overPlatform(p) || p.getY() < currentY - 2
                    || p.getY() > currentY + 2.8) {
                playersInside.remove(p.getUuid());
                continue;
            }
            if (!aboard && isOnPlatform(p, 0.65)) {
                playersInside.add(p.getUuid());
                aboard = true;
            }
            if (aboard) riders.add(p);
        }
        double next = currentY < targetY ? Math.min(currentY + 0.1, targetY) : Math.max(currentY - 0.1, targetY);
        // Snap to the floor: summed 0.1 steps stop just short of it and the cabin floor lands a block low.
        if (Math.abs(next - targetY) < 0.001) next = targetY;
        double delta = next - currentY;
        currentY = next;
        if (panel != null) panel.updateScreen(w);
        shiftEntities(w, delta);
        for (ServerPlayerEntity p : riders) {
            p.setVelocity(p.getVelocity().x, 0, p.getVelocity().z);
            p.fallDistance = 0;
            double feet = p.getY();
            // Reconcile small client movement delays against the moving floor.
            // Keep riders supported when a delayed client reports a position below the moving floor.
            // Preserve their height above the floor while jumping.
            double oldFloor = currentY - delta;
            if (feet <= oldFloor + 0.08) feet = oldFloor;
            p.setPosition(p.getX(), Math.max(currentY, feet + delta), p.getZ());
            if (net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.canSend(p, com.maniac.mod.net.Net.ElevatorStep.ID)) {
                net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(p, new com.maniac.mod.net.Net.ElevatorStep(delta, currentY));
            }
        }
        if (Math.abs(currentY - targetY) > 0.001) return;
        for (int x = minX; x <= maxX; x++) for (int z = minZ; z <= maxZ; z++) {
            w.setBlockState(new BlockPos(x, (int) currentY - 1, z), Blocks.SMOOTH_QUARTZ_SLAB.getDefaultState().with(SlabBlock.TYPE, SlabType.TOP));
            w.setBlockState(new BlockPos(x, (int) currentY + 3, z), Blocks.SMOOTH_QUARTZ_SLAB.getDefaultState().with(SlabBlock.TYPE, SlabType.TOP));
        }
        setCabinSlabs(w, (int) currentY, false);
        moving = false;
        playersInside.clear();
        setDoors(w, true);
        for (int i = 0; i < floors.length; i++) if (floors[i].y() == targetY) currentFloorIndex = i;
        if (panel != null) panel.updateScreen(w);
        for (ServerPlayerEntity p : riders) g.notice(p, "Этаж: " + floors[currentFloorIndex].name(), 1);
    }
    void shiftEntities(ServerWorld w, double deltaY)
    {
        for (UUID uuid :buttonsInside.values())
                {
                    Entity e = w.getEntity(uuid);
                    if (e==null) continue;
                    else e.setPosition(e.getX(), e.getY() + deltaY, e.getZ());
                }
        for (UUID uuid : buttonDecorations) {
            Entity e = w.getEntity(uuid);
            if (e != null) e.setPosition(e.getX(), e.getY() + deltaY, e.getZ());
        }
        for (UUID uuid : cabinSlabs)
        {
            Entity e = w.getEntity(uuid);
            if (e==null) continue;
            else e.setPosition(e.getX(), e.getY() + deltaY, e.getZ());
        }
    }
    public ActionResult onUseBlock(ServerPlayerEntity p, BlockPos pos, Game.PState s) {
        ServerWorld w = g.world();
        ItemStack h = g.held(p);
        // generators
        if (pos.equals(ChristmasFactory.GEN_A) || pos.equals(ChristmasFactory.GEN_B)) {
            if (!g.cfg.escapeCheckpoint || s.role == Game.Role.MANIAC) return ActionResult.FAIL;
            boolean a = pos.equals(ChristmasFactory.GEN_A);
            int lvl = a ? genA : genB;
            if (lvl >= 3) { g.notice(p, "Генератор заправлен", 0); return ActionResult.FAIL; }
            if (!Items.mid(h).equals("fuel")) { g.notice(p, "Генератору нужно топливо (" + lvl + "/3)", 3); return ActionResult.FAIL; }
            if (!g.pourFuel(p, a ? "genA" : "genB", "Заправка генератора")) return ActionResult.SUCCESS;
            lvl++;
            if (a) genA = lvl; else genB = lvl;
            w.setBlockState(pos, Blocks.WATER_CAULDRON.getDefaultState().with(LeveledCauldronBlock.LEVEL, lvl));
            Ents.playAt(w, Vec3d.ofCenter(pos), lvl == 3 ? "custom.sounds.generator" : "minecraft:item.bucket.empty", 1, 1);
            g.notice(p, "Генератор " + (a ? "А" : "Б") + ": " + lvl + "/3", 1);
            return ActionResult.SUCCESS;
        }
        for (int i=0;i< (int)floors.length;i++)
        {
            if(pos.equals(floors[i].callButtonOutside())==true){
                callElevator(w, i, p);
                return ActionResult.SUCCESS;
            }
        }
        return null;
    }
    private boolean overPlatform(ServerPlayerEntity p) {
        return isOverCabin(p.getBoundingBox());
    }

    public static boolean isOverCabin(Box b) {
        return b.maxX > -146 && b.minX < -144 && b.maxZ > -18 && b.minZ < -14;
    }

    private boolean isOnPlatform(ServerPlayerEntity p, double tolerance) {
        return !p.isSpectator() && overPlatform(p) && Math.abs(p.getY() - currentY) <= tolerance;
    }

    Box cabinBox() {
        return new Box(bounds[0].minX(), currentY - 1, bounds[0].minZ(),
                bounds[0].maxX() + 1, currentY + bounds[0].height(), bounds[0].maxZ() + 1);
    }
    void setDoors(ServerWorld w, boolean open) {
        setDoorsAt(w, (int) Math.round(currentY), open);
    }

    private void setDoorsAt(ServerWorld w, int y, boolean open) {
        int x = bounds[0].minX() + 2;
        int z = bounds[0].minZ();
        for (int h = 0; h < 3; h++) {
            for (int side = 1; side <= 2; side++) {
                BlockPos pos = new BlockPos(x, y + h, z + side);
                w.setBlockState(pos, open ? Blocks.AIR.getDefaultState()
                        : Blocks.POLISHED_BLACKSTONE_WALL.getDefaultState(),
                        Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
            }
        }
        if (open) return;
        // Compute all four connections against the actual surrounding blocks.
        for (int pass = 0; pass < 2; pass++) {
            for (int h = 0; h < 3; h++) {
                for (int side = 1; side <= 2; side++) {
                    BlockPos pos = new BlockPos(x, y + h, z + side);
                    BlockState state = w.getBlockState(pos);
                    for (net.minecraft.util.math.Direction dir : net.minecraft.util.math.Direction.values()) {
                        BlockPos neighbor = pos.offset(dir);
                        state = state.getStateForNeighborUpdate(w, w, pos, dir, neighbor,
                                w.getBlockState(neighbor), w.getRandom());
                    }
                    w.setBlockState(pos, state, Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
                }
            }
        }
    }
    public ActionResult onUseEntity(ServerPlayerEntity p, Game.Obj o)
    {
        ServerWorld w =g.world();
        switch (o.kind()) {
            case "elevator_button_0" -> {
                callElevator(w, 0, p);
                return ActionResult.SUCCESS;
            }
            case "elevator_button_1" -> {
                callElevator(w, 1, p);
                return ActionResult.SUCCESS;
            }
            case "elevator_button_2" -> {
                callElevator(w, 2, p);
                return ActionResult.SUCCESS;
            }
            case "elevator_button_3" -> {
                callElevator(w, 3, p);
                return ActionResult.SUCCESS;
            }
            case "elevator_button_4" -> {
                callElevator(w, 4, p);
                return ActionResult.SUCCESS;
            }
        }
        return null;
    }
    private void setCabinSlabs(ServerWorld w, int y, boolean place)
    {
        if (place == true)
        {   for (int x = -146;x<=-145;x++) {
            for (int z = -18;z<=-15;z++)
            {
                DisplayEntity.BlockDisplayEntity pol = EntityType.BLOCK_DISPLAY.spawn(w, new BlockPos(x, y - 1, z), SpawnReason.COMMAND);
                if (pol != null) {
                    pol.addCommandTag(Ents.TAG);
                    pol.setBlockState(Blocks.SMOOTH_QUARTZ_SLAB.getDefaultState().with(SlabBlock.TYPE, SlabType.TOP));
                    pol.refreshPositionAndAngles(x, y - 1, z, 0, 0);
                    cabinSlabs.add(pol.getUuid());
                }
                DisplayEntity.BlockDisplayEntity pot = EntityType.BLOCK_DISPLAY.spawn(w, new BlockPos(x, y + 3, z), SpawnReason.COMMAND);
                if (pot != null) {
                    pot.addCommandTag(Ents.TAG);
                    pot.setBlockState(Blocks.SMOOTH_QUARTZ_SLAB.getDefaultState().with(SlabBlock.TYPE, SlabType.TOP));
                    pot.refreshPositionAndAngles(x, y + 3, z, 0, 0);
                    cabinSlabs.add(pot.getUuid());
                }
            }
            }
        }
        else
        {
            for (UUID uuid : cabinSlabs) { //запустил цикл по списку
                Entity e = w.getEntity(uuid);
                if (e != null) {
                    e.discard();
                }
            }
            cabinSlabs.clear();
        }
    }
}


