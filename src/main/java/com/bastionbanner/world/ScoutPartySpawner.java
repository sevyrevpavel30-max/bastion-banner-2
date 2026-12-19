package com.bastionbanner.world;

import com.bastionbanner.data.BastionSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.horse.Donkey;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.entity.monster.Vindicator;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class ScoutPartySpawner {
    private ScoutPartySpawner() {}

    @Nullable
    public static BastionSavedData.ScoutRecord trySpawnScoutParty(ServerLevel level, BlockPos anchor, int minDist, int maxDist) {
        RandomSource rand = level.getRandom();
        BlockPos spawnPos = findSafeRoadPoint(level, anchor, minDist, maxDist, rand);
        if (spawnPos == null) {
            return null;
        }

        List<UUID> raiderIds = new ArrayList<>();

        // 1. Handler Pillager (no Bad Omen banner)
        Pillager handler = EntityType.PILLAGER.create(level);
        if (handler == null) return null;
        handler.moveTo(spawnPos.getX() + 0.5D, spawnPos.getY(), spawnPos.getZ() + 0.5D, rand.nextFloat() * 360.0F, 0.0F);
        handler.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.CROSSBOW));
        handler.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        handler.setPatrolLeader(false);
        handler.setCanJoinRaid(false);
        handler.setPersistenceRequired();
        handler.goalSelector.addGoal(5, new SiegeRaiderGoals.TetherToAreaGoal(handler, spawnPos, 18.0D));
        level.addFreshEntity(handler);
        raiderIds.add(handler.getUUID());

        // 2. Escort Raider (50% Pillager, 50% Vindicator)
        if (rand.nextBoolean()) {
            Pillager escort = EntityType.PILLAGER.create(level);
            if (escort != null) {
                escort.moveTo(spawnPos.getX() + 2.0D, spawnPos.getY(), spawnPos.getZ() + 1.0D, rand.nextFloat() * 360.0F, 0.0F);
                escort.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.CROSSBOW));
                escort.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
                escort.setPatrolLeader(false);
                escort.setCanJoinRaid(false);
                escort.setPersistenceRequired();
                escort.goalSelector.addGoal(5, new SiegeRaiderGoals.TetherToAreaGoal(escort, spawnPos, 18.0D));
                level.addFreshEntity(escort);
                raiderIds.add(escort.getUUID());
            }
        } else {
            Vindicator escort = EntityType.VINDICATOR.create(level);
            if (escort != null) {
                escort.moveTo(spawnPos.getX() + 2.0D, spawnPos.getY(), spawnPos.getZ() + 1.0D, rand.nextFloat() * 360.0F, 0.0F);
                escort.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_AXE));
                escort.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
                escort.setPatrolLeader(false);
                escort.setCanJoinRaid(false);
                escort.setPersistenceRequired();
                escort.goalSelector.addGoal(5, new SiegeRaiderGoals.TetherToAreaGoal(escort, spawnPos, 18.0D));
                level.addFreshEntity(escort);
                raiderIds.add(escort.getUUID());
            }
        }

        // 3. Tamed Saddled Pack Donkey with Loot Chest, leashed to the handler!
        UUID donkeyId = null;
        Donkey donkey = EntityType.DONKEY.create(level);
        if (donkey != null) {
            donkey.moveTo(spawnPos.getX() - 1.5D, spawnPos.getY(), spawnPos.getZ() - 1.0D, rand.nextFloat() * 360.0F, 0.0F);
            configurePackDonkeyWithLoot(donkey, rand);
            donkey.setPersistenceRequired();
            level.addFreshEntity(donkey);
            donkey.setLeashedTo(handler, true);
            donkeyId = donkey.getUUID();
        }

        Component dir = DirectionUtil.getDirectionComponent(anchor, spawnPos);
        int dist = (int) Math.round(Math.sqrt(anchor.distSqr(spawnPos)));
        for (Player p : level.players()) {
            if (p.blockPosition().distSqr(anchor) < 160.0D * 160.0D) {
                p.sendSystemMessage(Component.translatable("msg.bastionbanner.scout.spotted", dir, dist));
            }
        }

        return new BastionSavedData.ScoutRecord(spawnPos, raiderIds, donkeyId, 0);
    }

    /**
     * Safely configures a tamed, saddled Donkey with a 15-slot chest full of stolen village goods & contraband
     * using vanilla NBT deserialization so the 17-slot chested horse inventory initializes cleanly.
     */
    private static void configurePackDonkeyWithLoot(Donkey donkey, RandomSource rand) {
        CompoundTag nbt = new CompoundTag();
        donkey.addAdditionalSaveData(nbt);
        nbt.putBoolean("Tame", true);
        nbt.putBoolean("ChestedHorse", true);

        CompoundTag saddleTag = new ItemStack(Items.SADDLE).save(new CompoundTag());
        nbt.put("SaddleItem", saddleTag);

        List<ItemStack> loot = buildScoutLoot(rand);
        ListTag itemsTag = new ListTag();
        for (int i = 0; i < Math.min(loot.size(), 15); i++) {
            ItemStack stack = loot.get(i);
            if (!stack.isEmpty()) {
                CompoundTag itemTag = stack.save(new CompoundTag());
                itemTag.putByte("Slot", (byte) (i + 2)); // Slots 2..16 are the 15 chest slots in AbstractChestedHorse
                itemsTag.add(itemTag);
            }
        }
        nbt.put("Items", itemsTag);
        donkey.readAdditionalSaveData(nbt);
    }

    private static List<ItemStack> buildScoutLoot(RandomSource rand) {
        List<ItemStack> loot = new ArrayList<>();
        loot.add(new ItemStack(Items.EMERALD, 3 + rand.nextInt(6)));
        loot.add(new ItemStack(Items.BREAD, 4 + rand.nextInt(6)));
        loot.add(new ItemStack(Items.ARROW, 12 + rand.nextInt(16)));
        loot.add(new ItemStack(Items.IRON_INGOT, 2 + rand.nextInt(4)));

        // Stolen village goods
        ItemStack[] stolen = new ItemStack[]{
                new ItemStack(Items.COOKED_BEEF, 3 + rand.nextInt(4)),
                new ItemStack(Items.LEATHER, 3 + rand.nextInt(5)),
                new ItemStack(Items.WHITE_WOOL, 4 + rand.nextInt(6)),
                new ItemStack(Items.BOOK, 2 + rand.nextInt(3)),
                new ItemStack(Items.TORCH, 8 + rand.nextInt(12)),
                new ItemStack(Items.GOLD_NUGGET, 6 + rand.nextInt(10))
        };
        for (int i = 0; i < 3; i++) {
            loot.add(stolen[rand.nextInt(stolen.length)].copy());
        }

        // Biome contraband / rare spoil
        int r = rand.nextInt(100);
        if (r < 25) loot.add(new ItemStack(Items.PACKED_ICE, 4 + rand.nextInt(5)));
        else if (r < 50) loot.add(new ItemStack(Items.HONEY_BOTTLE, 2 + rand.nextInt(2)));
        else if (r < 75) loot.add(new ItemStack(Items.AMETHYST_SHARD, 3 + rand.nextInt(4)));
        else if (r < 90) loot.add(new ItemStack(Items.NAME_TAG, 1));
        else loot.add(new ItemStack(Items.DIAMOND, 1 + rand.nextInt(2)));

        return loot;
    }

    @Nullable
    public static BlockPos findSafeRoadPoint(ServerLevel level, BlockPos anchor, int minDist, int maxDist, RandomSource rand) {
        for (int attempt = 0; attempt < 24; attempt++) {
            double angle = rand.nextDouble() * Math.PI * 2.0D;
            double dist = minDist + rand.nextDouble() * Math.max(1, maxDist - minDist);
            int x = anchor.getX() + (int) Math.round(Math.cos(angle) * dist);
            int z = anchor.getZ() + (int) Math.round(Math.sin(angle) * dist);
            if (!level.isLoaded(new BlockPos(x, anchor.getY(), z))) {
                continue;
            }
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            if (y <= level.getMinBuildHeight() + 5) continue;

            BlockPos ground = new BlockPos(x, y - 1, z);
            BlockPos stand = new BlockPos(x, y, z);
            BlockState gs = level.getBlockState(ground);
            if (gs.isSolidRender(level, ground)
                    && !gs.is(Blocks.WATER)
                    && !gs.is(Blocks.LAVA)
                    && level.getBlockState(stand).isAir()
                    && level.getBlockState(stand.above()).isAir()) {
                return stand;
            }
        }
        return null;
    }
}
