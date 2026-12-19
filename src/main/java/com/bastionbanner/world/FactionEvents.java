package com.bastionbanner.world;

import com.bastionbanner.config.BastionConfig;
import com.bastionbanner.data.BastionSavedData;
import com.bastionbanner.entity.GuardEntity;
import com.bastionbanner.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.monster.Evoker;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.entity.monster.Ravager;
import net.minecraft.world.entity.monster.Vindicator;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.entity.living.LivingChangeTargetEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.List;

public final class FactionEvents {
    private static final String TAG_WARBAND_OWNER = "BastionWarbandOwner";
    private static final String TAG_WARBAND_UNTIL = "BastionWarbandUntil";

    private FactionEvents() {}

    /**
     * Reputation shifts on combat kills.
     */
    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer player)) {
            return;
        }
        LivingEntity victim = event.getEntity();
        if (victim instanceof Raider) {
            int gain = (victim instanceof Evoker || victim instanceof Ravager) ? 6 : 3;
            FactionHelper.changeReputation(player, gain);
        } else if (victim instanceof Villager) {
            FactionHelper.changeReputation(player, -12);
        } else if (victim instanceof GuardEntity || victim instanceof IronGolem) {
            FactionHelper.changeReputation(player, -15);
        }
    }

    /**
     * Reputation shifts on breaking Village Bells or Raider Camp Banners.
     */
    @SubscribeEvent
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer player)) {
            return;
        }
        BlockState state = event.getState();
        if (state.is(Blocks.BELL)) {
            FactionHelper.changeReputation(player, -15);
        } else if (state.is(ModBlocks.CAMP_BANNER.get())) {
            FactionHelper.changeReputation(player, 20);
        }
    }

    /**
     * Raider Truce (rep <= -30): Raiders do not target allied players unless recently attacked by them.
     */
    @SubscribeEvent
    public static void onTargetChange(LivingChangeTargetEvent event) {
        if (!(event.getEntity() instanceof Raider raider)) {
            return;
        }
        if (!(event.getNewTarget() instanceof ServerPlayer player)) {
            return;
        }
        if (FactionHelper.isRaiderAlly(player) && !wasRecentlyAttackedBy(raider, player)) {
            event.setCanceled(true);
        }
    }

    /**
     * Keeps Raider Truce active AND runs Warband follow / village assault AI for rallied raiders.
     */
    @SubscribeEvent
    public static void onRaiderTick(LivingEvent.LivingTickEvent event) {
        if (!(event.getEntity() instanceof Raider raider)) {
            return;
        }
        if (!(raider.level() instanceof ServerLevel level)) {
            return;
        }
        if ((raider.tickCount + raider.getId()) % 20 != 0) {
            return;
        }

        // Enforce truce if currently targeting an allied player
        if (raider.getTarget() instanceof ServerPlayer targetPlayer) {
            if (FactionHelper.isRaiderAlly(targetPlayer) && !wasRecentlyAttackedBy(raider, targetPlayer)) {
                raider.setTarget(null);
            }
        }

        // Handle Goat Horn Warband behavior
        var tag = raider.getPersistentData();
        if (tag.hasUUID(TAG_WARBAND_OWNER)) {
            long until = tag.getLong(TAG_WARBAND_UNTIL);
            if (level.getGameTime() > until) {
                tag.remove(TAG_WARBAND_OWNER);
                tag.remove(TAG_WARBAND_UNTIL);
                return;
            }
            Entity ownerEnt = level.getEntity(tag.getUUID(TAG_WARBAND_OWNER));
            if (!(ownerEnt instanceof ServerPlayer warlord) || !warlord.isAlive() || !FactionHelper.isRaiderAlly(warlord)) {
                return;
            }

            // Priority 1: Assault nearby Guards, Iron Golems, or Villagers
            if (raider.getTarget() == null || !raider.getTarget().isAlive()) {
                LivingEntity prey = findNearestVillageTarget(level, raider, 32.0D);
                if (prey != null) {
                    raider.setTarget(prey);
                    return;
                }
            }

            // Priority 2: March alongside the Warlord
            if (raider.getTarget() == null && raider.distanceToSqr(warlord) > 49.0D && raider.distanceToSqr(warlord) < 4096.0D) {
                raider.getNavigation().moveTo(warlord, 1.15D);
            }
        }
    }

    /**
     * Right-clicking an allied Pillager at Warlord rep (<= -60) opens the Raider Black Market.
     */
    @SubscribeEvent
    public static void onPillagerInteract(PlayerInteractEvent.EntityInteract event) {
        if (event.getHand() != InteractionHand.MAIN_HAND) {
            return;
        }
        if (!(event.getTarget() instanceof Pillager pillager)) {
            return;
        }
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (FactionHelper.isRaiderWarlord(player) && !wasRecentlyAttackedBy(pillager, player)) {
            BlackMarketMerchant.openFor(player);
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    /**
     * Goat Horn faction command:
     * - Raider Warlord (<= -60): rallies nearby raiders & summons a warband to follow and raid villages!
     * - Citadel Champion (>= +50): rallies nearby Citadel Guards with Speed & Resistance!
     */
    @SubscribeEvent
    public static void onUseGoatHorn(PlayerInteractEvent.RightClickItem event) {
        if (event.getHand() != InteractionHand.MAIN_HAND) {
            return;
        }
        if (!event.getItemStack().is(Items.GOAT_HORN)) {
            return;
        }
        if (!(event.getEntity() instanceof ServerPlayer player) || !(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        if (player.getCooldowns().isOnCooldown(Items.GOAT_HORN)) {
            return;
        }

        BastionSavedData data = BastionSavedData.get(level);
        long now = level.getGameTime();

        // DARK SIDE: Raider Warlord Horn
        if (FactionHelper.isRaiderWarlord(player)) {
            if (now - data.getLastHornRallyTick(player.getUUID()) < 300L) {
                return;
            }
            data.setLastHornRallyTick(player.getUUID(), now);

            List<Raider> nearby = level.getEntitiesOfClass(
                    Raider.class,
                    player.getBoundingBox().inflate(48.0D),
                    r -> r.isAlive() && !wasRecentlyAttackedBy(r, player)
            );

            // Summon fresh 3-raider warband if fewer than 3 are nearby and summon cooldown passed
            int summoned = 0;
            int summonCd = BastionConfig.HORN_SUMMON_COOLDOWN_TICKS.get();
            if (nearby.size() < 3 && (now - data.getLastHornSummonTick(player.getUUID()) >= summonCd)) {
                data.setLastHornSummonTick(player.getUUID(), now);
                summoned = spawnWarbandReinforcements(level, player, nearby);
            }

            long warbandUntil = now + 6000L; // 5 minutes
            for (Raider r : nearby) {
                r.setTarget(null);
                r.getPersistentData().putUUID(TAG_WARBAND_OWNER, player.getUUID());
                r.getPersistentData().putLong(TAG_WARBAND_UNTIL, warbandUntil);
                r.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 300, 0));
                if (r instanceof Vindicator v) {
                    v.goalSelector.addGoal(1, new SiegeRaiderGoals.BreakGateGoal(v));
                }
                level.sendParticles(ParticleTypes.ANGRY_VILLAGER, r.getX(), r.getY() + 2.0D, r.getZ(), 4, 0.3D, 0.2D, 0.3D, 0.02D);
            }

            if (summoned > 0) {
                player.displayClientMessage(Component.translatable("msg.bastionbanner.horn.raider_summon", nearby.size(), summoned), true);
            } else {
                player.displayClientMessage(Component.translatable("msg.bastionbanner.horn.raider_rally", nearby.size()), true);
            }
            return;
        }

        // LIGHT SIDE: Citadel Champion Horn
        if (FactionHelper.isCitadelChampion(player)) {
            if (now - data.getLastHornRallyTick(player.getUUID()) < 300L) {
                return;
            }
            data.setLastHornRallyTick(player.getUUID(), now);

            List<GuardEntity> guards = level.getEntitiesOfClass(
                    GuardEntity.class,
                    player.getBoundingBox().inflate(40.0D),
                    GuardEntity::isAlive
            );
            for (GuardEntity g : guards) {
                g.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 300, 0));
                g.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 300, 0));
                if (!g.isHoldPost()) {
                    g.getNavigation().moveTo(player, 1.15D);
                }
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER, g.getX(), g.getY() + 2.0D, g.getZ(), 5, 0.3D, 0.2D, 0.3D, 0.02D);
            }
            level.playSound(null, player.blockPosition(), SoundEvents.BELL_RESONATE, SoundSource.PLAYERS, 0.8F, 1.2F);
            player.displayClientMessage(Component.translatable("msg.bastionbanner.horn.guard_rally", guards.size()), true);
        }
    }

    private static int spawnWarbandReinforcements(ServerLevel level, ServerPlayer warlord, List<Raider> outList) {
        RandomSource rand = level.getRandom();
        BlockPos pos = ScoutPartySpawner.findSafeRoadPoint(level, warlord.blockPosition(), 10, 20, rand);
        if (pos == null) {
            pos = warlord.blockPosition();
        }
        int spawned = 0;
        for (int i = 0; i < 2; i++) {
            Pillager p = EntityType.PILLAGER.create(level);
            if (p != null) {
                p.moveTo(pos.getX() + i * 1.5D, pos.getY(), pos.getZ(), rand.nextFloat() * 360.0F, 0.0F);
                p.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.CROSSBOW));
                p.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
                p.setPatrolLeader(false);
                p.setCanJoinRaid(false);
                level.addFreshEntity(p);
                outList.add(p);
                spawned++;
            }
        }
        Vindicator v = EntityType.VINDICATOR.create(level);
        if (v != null) {
            v.moveTo(pos.getX() - 1.5D, pos.getY(), pos.getZ() + 1.0D, rand.nextFloat() * 360.0F, 0.0F);
            v.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_AXE));
            v.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
            v.setPatrolLeader(false);
            v.setCanJoinRaid(false);
            level.addFreshEntity(v);
            outList.add(v);
            spawned++;
        }
        return spawned;
    }

    private static LivingEntity findNearestVillageTarget(ServerLevel level, Raider raider, double radius) {
        AABB box = raider.getBoundingBox().inflate(radius);
        List<GuardEntity> guards = level.getEntitiesOfClass(GuardEntity.class, box, GuardEntity::isAlive);
        if (!guards.isEmpty()) return guards.get(0);
        List<IronGolem> golems = level.getEntitiesOfClass(IronGolem.class, box, IronGolem::isAlive);
        if (!golems.isEmpty()) return golems.get(0);
        List<Villager> villagers = level.getEntitiesOfClass(Villager.class, box, v -> v.isAlive() && !v.isBaby());
        if (!villagers.isEmpty()) return villagers.get(0);
        return null;
    }

    private static boolean wasRecentlyAttackedBy(Raider raider, ServerPlayer player) {
        return raider.getLastHurtByMob() == player && (raider.tickCount - raider.getLastHurtByMobTimestamp()) < 200;
    }
}
