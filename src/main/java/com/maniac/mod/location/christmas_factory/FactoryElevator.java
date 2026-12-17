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
        floors[4] = new Floor("чердак", 37, new BlockPos(-143, 38, -18));
        bounds = new CabinBounds[1];
        bounds[0] = new CabinBounds(-146, -145, -18, -15, 3);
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
        buttonsInside.clear();
        genA = genB = 0;
        if (w.getBlockState(ChristmasFactory.GEN_A).isOf(Blocks.WATER_CAULDRON)) w.setBlockState(ChristmasFactory.GEN_A, Blocks.CAULDRON.getDefaultState());
        if (w.getBlockState(ChristmasFactory.GEN_B).isOf(Blocks.WATER_CAULDRON)) w.setBlockState(ChristmasFactory.GEN_B, Blocks.CAULDRON.getDefaultState());
        for (Entity e : w.iterateEntities()) {
            for (String t : e.getCommandTags()) {
                if(!(e instanceof InteractionEntity)) continue;
                if (!t.startsWith("elevator_button_")) continue;
                UUID uuid = e.getUuid();
                try {
                    int i = Integer.parseInt(t.substring(16));
                    if (i >= 0 && i < floors.length) buttonsInside.put(i, e.getUuid());
                } catch (NumberFormatException ignored) {
                }
                Game.Obj obj = new Game.Obj(t, ItemStack.EMPTY, null, null);
                g.objs.put(uuid, obj);
            }
        }
        shiftEntities(w, 6 - oldY);
        for(int x=minX;x<=maxX;x++) {
            for(int z=minZ;z<=maxZ;z++) {
                w.setBlockState(new BlockPos(x, (int) (currentY - 1), z), Blocks.SMOOTH_QUARTZ_SLAB.getDefaultState().with(SlabBlock.TYPE, SlabType.TOP));
                w.setBlockState(new BlockPos(x, (int) (currentY + 3), z), Blocks.SMOOTH_QUARTZ_SLAB.getDefaultState().with(SlabBlock.TYPE, SlabType.TOP));
            }
        }
        setCabinSlabs(w, 0, false);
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
        if (currentFloorIndex == floorIndex) return;
        targetY = floors[floorIndex].y;
        setDoors(w, false);
        for(int x=minX;x<=maxX;x++) {
            for(int z=minZ;z<=maxZ;z++) {
                w.setBlockState(new BlockPos(x, (int) (currentY - 1), z), Blocks.AIR.getDefaultState());
                w.setBlockState(new BlockPos(x, (int) (currentY + 3), z), Blocks.AIR.getDefaultState());
            }
        }
        setCabinSlabs(w, (int)currentY, true);
        moving = true;
        g.notice(p, "Лифт вызван", 0);
    }
    public void tick(ServerWorld w)
    {
        if (moving == false) return;
        double prevY = currentY;
        double deltaY;
        if (currentY != targetY)
        {
            if (currentY < targetY)
            {
                currentY = Math.min(currentY + 0.1, targetY);
            }
            else if (currentY>targetY)
            {
                currentY = Math.max(currentY - 0.1, targetY);
            }
            deltaY = currentY - prevY;
            if (Math.abs(currentY - targetY) < 0.001)
            {
                for(int x=minX;x<=maxX;x++) {
                    for(int z=minZ;z<=maxZ;z++) {
                        w.setBlockState(new BlockPos(x, (int) (currentY - 1), z), Blocks.SMOOTH_QUARTZ_SLAB.getDefaultState().with(SlabBlock.TYPE, SlabType.TOP));
                        w.setBlockState(new BlockPos(x, (int) (currentY + 3), z), Blocks.SMOOTH_QUARTZ_SLAB.getDefaultState().with(SlabBlock.TYPE, SlabType.TOP));
                    }
                }
                setCabinSlabs(w, (int)currentY, false);
                moving = false;
                setDoors(w,true);
                for (int i = 0; i < floors.length; i++) {
                    if (floors[i].y() == targetY) {
                        currentFloorIndex = i;
                        break;
                    }
                }
                for (ServerPlayerEntity p : w.getPlayers()) {
                    if (cabinBox().intersects(p.getBoundingBox())) {
                        g.notice(p, "Этаж: " + floors[currentFloorIndex].name(), 1);
                    }
                }
            }
            shiftEntities(w, deltaY);
        }
        for (ServerPlayerEntity p : w.getPlayers())
        {
            deltaY = currentY - prevY;
            if (cabinBox().intersects(p.getBoundingBox()))
            {
                p.setPosition(p.getX(), p.getY() + deltaY, p.getZ());
            }
        }
    }
    void shiftEntities(ServerWorld w, double deltaY)
    {
        for (UUID uuid :buttonsInside.values())
                {
                    Entity e = w.getEntity(uuid);
                    if (e==null) continue;
                    else e.setPosition(e.getX(), e.getY() + deltaY, e.getZ());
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
            g.consumeHeld(p);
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
    Box cabinBox() {
        return new Box(bounds[0].minX(), currentY - 1, bounds[0].minZ(),
                bounds[0].maxX() + 1, currentY + bounds[0].height(), bounds[0].maxZ() + 1);
    }
    void setDoors(ServerWorld w, boolean open) {
        int z = bounds[0].minZ();
        int x = bounds[0].minX() + 2;
        for (int i = (int) currentY; i <= (int) currentY + 2; i++) {
            if (open) {
                w.setBlockState(new BlockPos(x, i, z + 1), Blocks.AIR.getDefaultState());
                w.setBlockState(new BlockPos(x, i, z + 2), Blocks.AIR.getDefaultState());
            } else {
                BlockState s1 = Blocks.POLISHED_BLACKSTONE_WALL.getDefaultState()
                        .with(WallBlock.NORTH_SHAPE, WallShape.NONE)
                        .with(WallBlock.SOUTH_SHAPE, WallShape.LOW)
                        .with(WallBlock.EAST_SHAPE, WallShape.NONE)
                        .with(WallBlock.WEST_SHAPE, WallShape.NONE)
                        .with(WallBlock.UP, true);
                w.setBlockState(new BlockPos(x, i, z + 1), s1);

                BlockState s2 = Blocks.POLISHED_BLACKSTONE_WALL.getDefaultState()
                        .with(WallBlock.NORTH_SHAPE, WallShape.LOW)
                        .with(WallBlock.SOUTH_SHAPE, WallShape.NONE)
                        .with(WallBlock.EAST_SHAPE, WallShape.NONE)
                        .with(WallBlock.WEST_SHAPE, WallShape.NONE)
                        .with(WallBlock.UP, true);
                w.setBlockState(new BlockPos(x, i, z + 2), s2);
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
                    pol.setBlockState(Blocks.SMOOTH_QUARTZ_SLAB.getDefaultState().with(SlabBlock.TYPE, SlabType.TOP));
                    pol.refreshPositionAndAngles(x + 0.5, y, z + 0.5, 0, 0);
                    cabinSlabs.add(pol.getUuid());
                }
                DisplayEntity.BlockDisplayEntity pot = EntityType.BLOCK_DISPLAY.spawn(w, new BlockPos(x, y + 3, z), SpawnReason.COMMAND);
                if (pot != null) {
                    pot.setBlockState(Blocks.SMOOTH_QUARTZ_SLAB.getDefaultState().with(SlabBlock.TYPE, SlabType.TOP));
                    pot.refreshPositionAndAngles(x + 0.5, y, z + 0.5, 0, 0);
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


