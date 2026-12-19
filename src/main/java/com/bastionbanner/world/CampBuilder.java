package com.bastionbanner.world;

import com.bastionbanner.BastionBannerMod;
import com.bastionbanner.config.BastionConfig;
import com.bastionbanner.data.BastionSavedData;
import com.bastionbanner.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.entity.monster.Vindicator;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockIgnoreProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

import javax.annotation.Nullable;
import java.util.Optional;

public final class CampBuilder {
    private static final ResourceLocation[] CAMP_TEMPLATES = new ResourceLocation[]{
            new ResourceLocation(BastionBannerMod.MODID, "camp_1"),
            new ResourceLocation(BastionBannerMod.MODID, "camp_2")
    };

    private CampBuilder() {}

    @Nullable
    public static BastionSavedData.CampRecord tryBuildForwardCamp(ServerLevel level, BlockPos citadelPos, BastionSavedData data) {
        return tryBuildForwardCamp(level, citadelPos, data, -1);
    }

    /**
     * Builds one of the custom NBT raider camps (variantIndex: 0 = camp_1, 1 = camp_2, -1 = random).
     */
    @Nullable
    public static BastionSavedData.CampRecord tryBuildForwardCamp(ServerLevel level, BlockPos citadelPos, BastionSavedData data, int variantIndex) {
        RandomSource rand = level.getRandom();
        int minDist = BastionConfig.CAMP_MIN_DISTANCE.get();
        int maxDist = Math.max(minDist + 10, BastionConfig.CAMP_MAX_DISTANCE.get());

        BlockPos center = findNaturalFlatSite(level, citadelPos, minDist, maxDist, data, rand);
        if (center == null) {
            return null;
        }

        int chosenIdx = (variantIndex >= 0 && variantIndex < CAMP_TEMPLATES.length)
                ? variantIndex
                : rand.nextInt(CAMP_TEMPLATES.length);
        ResourceLocation templateId = CAMP_TEMPLATES[chosenIdx];

        StructureTemplateManager manager = level.getStructureManager();
        Optional<StructureTemplate> optTemplate = manager.get(templateId);

        BlockPos bannerPos;
        if (optTemplate.isPresent()) {
            bannerPos = placeNbtCamp(level, center, optTemplate.get(), rand);
        } else {
            BastionBannerMod.LOGGER.warn("Could not load structure template {}, using fallback camp.", templateId);
            bannerPos = placeFallbackCamp(level, center, rand);
        }

        // Spawn camp garrison around perimeter on safe ground
        spawnCampGarrison(level, center, rand);

        BastionSavedData.CampRecord record = new BastionSavedData.CampRecord(center, bannerPos, 20);
        data.addCamp(record);

        Component dir = DirectionUtil.getDirectionComponent(citadelPos, center);
        int dist = (int) Math.round(Math.sqrt(citadelPos.distSqr(center)));
        for (Player p : level.players()) {
            if (p.blockPosition().distSqr(citadelPos) < 220.0D * 220.0D) {
                p.sendSystemMessage(Component.translatable("msg.bastionbanner.camp.built", dir, dist));
            }
        }

        return record;
    }

    private static BlockPos placeNbtCamp(ServerLevel level, BlockPos center, StructureTemplate template, RandomSource rand) {
        Rotation rotation = Rotation.getRandom(rand);
        StructurePlaceSettings settings = new StructurePlaceSettings()
                .setRotation(rotation)
                .setMirror(Mirror.NONE)
                .setIgnoreEntities(true)
                .addProcessor(BlockIgnoreProcessor.STRUCTURE_BLOCK);

        // Compute exact rotated bounding box so camp stays perfectly centered on 'center'
        BoundingBox relBox = template.getBoundingBox(settings, BlockPos.ZERO);
        int boxW = relBox.maxX() - relBox.minX() + 1;
        int boxD = relBox.maxZ() - relBox.minZ() + 1;

        int baseY = center.getY();
        int originX = center.getX() - relBox.minX() - (boxW / 2);
        int originZ = center.getZ() - relBox.minZ() - (boxD / 2);
        BlockPos placeOrigin = new BlockPos(originX, baseY, originZ);
        BoundingBox worldBox = template.getBoundingBox(settings, placeOrigin);

        // 1. Prepare flat natural foundation underneath the camp footprint & clear low obstacles
        for (int x = worldBox.minX() - 1; x <= worldBox.maxX() + 1; x++) {
            for (int z = worldBox.minZ() - 1; z <= worldBox.maxZ() + 1; z++) {
                BlockPos floor = new BlockPos(x, baseY - 1, z);
                for (int dy = 1; dy <= 5; dy++) {
                    BlockPos below = floor.below(dy);
                    if (!level.getBlockState(below).isSolidRender(level, below)) {
                        level.setBlock(below, Blocks.DIRT.defaultBlockState(), Block.UPDATE_ALL);
                    } else {
                        break;
                    }
                }
                BlockState floorState = level.getBlockState(floor);
                if (!floorState.isSolidRender(level, floor) || floorState.is(Blocks.GRASS_BLOCK)) {
                    Block padBlock = (rand.nextInt(4) == 0) ? Blocks.COARSE_DIRT : Blocks.GRASS_BLOCK;
                    level.setBlock(floor, padBlock.defaultBlockState(), Block.UPDATE_ALL);
                }

                // Clear vegetation / stray blocks above ground up to 6 blocks high
                for (int dy = 0; dy <= 6; dy++) {
                    BlockPos airPos = new BlockPos(x, baseY + dy, z);
                    if (!level.getBlockState(airPos).isAir()) {
                        level.setBlock(airPos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    }
                }
            }
        }

        // 2. Place the player's NBT camp structure
        template.placeInWorld(level, placeOrigin, placeOrigin, settings, rand, Block.UPDATE_ALL);

        // 3. Locate the Camp Banner and populate any empty chests / barrels inside
        BlockPos foundBanner = null;
        boolean filledBarrel = false;
        int scanMaxY = Math.min(worldBox.maxY(), baseY + 6);

        for (int x = worldBox.minX(); x <= worldBox.maxX(); x++) {
            for (int y = worldBox.minY(); y <= scanMaxY; y++) {
                for (int z = worldBox.minZ(); z <= worldBox.maxZ(); z++) {
                    BlockPos pos = new BlockPos(x, y, z);
                    BlockState state = level.getBlockState(pos);
                    if (state.is(ModBlocks.CAMP_BANNER.get())) {
                        foundBanner = pos.immutable();
                    } else if (state.is(Blocks.CHEST)) {
                        fillCampLootChestIfEmpty(level, pos, rand);
                    } else if (state.is(Blocks.BARREL) && !filledBarrel) {
                        if (fillCampBarrelIfEmpty(level, pos, rand)) {
                            filledBarrel = true;
                        }
                    }
                }
            }
        }

        // Safety fallback if a structure somehow lacked a Camp Banner
        if (foundBanner == null) {
            foundBanner = center.above();
            level.setBlock(center, Blocks.DARK_OAK_FENCE.defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(foundBanner, ModBlocks.CAMP_BANNER.get().defaultBlockState(), Block.UPDATE_ALL);
        }
        return foundBanner;
    }

    private static BlockPos placeFallbackCamp(ServerLevel level, BlockPos center, RandomSource rand) {
        int baseY = center.getY();
        level.setBlock(center.below(), Blocks.COBBLESTONE.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(center, Blocks.DARK_OAK_FENCE.defaultBlockState(), Block.UPDATE_ALL);
        BlockPos bannerPos = center.above();
        level.setBlock(bannerPos, ModBlocks.CAMP_BANNER.get().defaultBlockState(), Block.UPDATE_ALL);
        BlockPos chestPos = center.east(2);
        level.setBlock(chestPos, Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
        fillCampLootChestIfEmpty(level, chestPos, rand);
        return bannerPos;
    }

    private static void spawnCampGarrison(ServerLevel level, BlockPos center, RandomSource rand) {
        int[][] offsets = {{6, 0}, {-6, 1}, {1, 6}, {-1, -6}};
        for (int[] off : offsets) {
            BlockPos sp = safeStandPos(level, center.getX() + off[0], center.getZ() + off[1], center.getY());
            Pillager p = EntityType.PILLAGER.create(level);
            if (p != null) {
                p.moveTo(sp.getX() + 0.5D, sp.getY(), sp.getZ() + 0.5D, rand.nextFloat() * 360.0F, 0.0F);
                p.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.CROSSBOW));
                p.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
                p.setPatrolLeader(false);
                p.setCanJoinRaid(false);
                p.setPersistenceRequired();
                p.goalSelector.addGoal(5, new SiegeRaiderGoals.TetherToAreaGoal(p, center, 18.0D));
                level.addFreshEntity(p);
            }
        }
        BlockPos capPos = safeStandPos(level, center.getX() + 5, center.getZ() - 5, center.getY());
        Vindicator captain = EntityType.VINDICATOR.create(level);
        if (captain != null) {
            captain.moveTo(capPos.getX() + 0.5D, capPos.getY(), capPos.getZ() + 0.5D, rand.nextFloat() * 360.0F, 0.0F);
            captain.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_AXE));
            captain.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
            captain.setPatrolLeader(false);
            captain.setCanJoinRaid(false);
            captain.setPersistenceRequired();
            captain.goalSelector.addGoal(5, new SiegeRaiderGoals.TetherToAreaGoal(captain, center, 16.0D));
            level.addFreshEntity(captain);
        }
    }

    private static BlockPos safeStandPos(ServerLevel level, int x, int z, int fallbackY) {
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        if (y <= level.getMinBuildHeight() + 4) {
            y = fallbackY;
        }
        return new BlockPos(x, y, z);
    }

    private static void fillCampLootChestIfEmpty(ServerLevel level, BlockPos chestPos, RandomSource rand) {
        BlockEntity be = level.getBlockEntity(chestPos);
        if (!(be instanceof Container c) || !c.isEmpty()) {
            return;
        }
        c.setItem(0, new ItemStack(Items.EMERALD, 6 + rand.nextInt(10)));
        c.setItem(1, new ItemStack(Items.IRON_INGOT, 4 + rand.nextInt(8)));
        c.setItem(2, new ItemStack(Items.ARROW, 16 + rand.nextInt(24)));
        c.setItem(3, new ItemStack(Items.COOKED_PORKCHOP, 5 + rand.nextInt(6)));
        c.setItem(4, new ItemStack(Items.CROSSBOW, 1));
        c.setItem(5, new ItemStack(Items.GOLD_INGOT, 2 + rand.nextInt(5)));
        if (rand.nextInt(100) < 45) {
            ItemStack sword = new ItemStack(Items.IRON_SWORD);
            sword.enchant(Enchantments.SHARPNESS, 2);
            c.setItem(6, sword);
        } else {
            c.setItem(6, new ItemStack(Items.DIAMOND, 1 + rand.nextInt(2)));
        }
        c.setChanged();
    }

    private static boolean fillCampBarrelIfEmpty(ServerLevel level, BlockPos barrelPos, RandomSource rand) {
        BlockEntity be = level.getBlockEntity(barrelPos);
        if (!(be instanceof Container c) || !c.isEmpty()) {
            return false;
        }
        c.setItem(0, new ItemStack(Items.BREAD, 4 + rand.nextInt(6)));
        c.setItem(1, new ItemStack(Items.COAL, 6 + rand.nextInt(8)));
        c.setItem(2, new ItemStack(Items.TORCH, 6 + rand.nextInt(8)));
        c.setItem(3, new ItemStack(Items.APPLE, 3 + rand.nextInt(4)));
        c.setChanged();
        return true;
    }

    @Nullable
    private static BlockPos findNaturalFlatSite(
            ServerLevel level,
            BlockPos citadelPos,
            int minDist,
            int maxDist,
            BastionSavedData data,
            RandomSource rand
    ) {
        int citadelRad = BastionConfig.CITADEL_RADIUS.get();
        int effectiveMin = Math.max(minDist, citadelRad + 24);

        for (int attempt = 0; attempt < 42; attempt++) {
            double angle = rand.nextDouble() * Math.PI * 2.0D;
            double dist = effectiveMin + rand.nextDouble() * Math.max(12, maxDist - effectiveMin);
            int cx = citadelPos.getX() + (int) Math.round(Math.cos(angle) * dist);
            int cz = citadelPos.getZ() + (int) Math.round(Math.sin(angle) * dist);
            BlockPos probe = new BlockPos(cx, citadelPos.getY(), cz);
            if (!level.isLoaded(probe)) {
                continue;
            }

            boolean tooCloseToCamp = false;
            for (BastionSavedData.CampRecord existing : data.getCamps()) {
                if (existing.center().distSqr(probe) < 52.0D * 52.0D) {
                    tooCloseToCamp = true;
                    break;
                }
            }
            if (tooCloseToCamp) continue;

            int minY = Integer.MAX_VALUE;
            int maxY = Integer.MIN_VALUE;
            boolean valid = true;

            for (int dx = -5; dx <= 5 && valid; dx += 2) {
                for (int dz = -5; dz <= 5 && valid; dz += 2) {
                    int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cx + dx, cz + dz);
                    if (y <= level.getMinBuildHeight() + 8) {
                        valid = false;
                        break;
                    }
                    BlockState ground = level.getBlockState(new BlockPos(cx + dx, y - 1, cz + dz));
                    if (!isNaturalSurface(ground)) {
                        valid = false;
                        break;
                    }
                    if (y < minY) minY = y;
                    if (y > maxY) maxY = y;
                }
            }

            if (valid && (maxY - minY) <= 3) {
                int centerY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cx, cz);
                return new BlockPos(cx, centerY, cz);
            }
        }
        return null;
    }

    private static boolean isNaturalSurface(BlockState state) {
        return state.is(Blocks.GRASS_BLOCK)
                || state.is(Blocks.DIRT)
                || state.is(Blocks.COARSE_DIRT)
                || state.is(Blocks.PODZOL)
                || state.is(Blocks.SAND)
                || state.is(Blocks.RED_SAND)
                || state.is(Blocks.SNOW_BLOCK)
                || state.is(Blocks.STONE)
                || state.is(Blocks.GRAVEL)
                || state.is(Blocks.MYCELIUM)
                || state.is(Blocks.MUD)
                || state.is(Blocks.TERRACOTTA);
    }
}
