package com.bastionbanner.world;

import com.bastionbanner.config.BastionConfig;
import com.bastionbanner.data.BastionSavedData;
import com.bastionbanner.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Evoker;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.entity.monster.Ravager;
import net.minecraft.world.entity.monster.Vindicator;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.Iterator;
import java.util.UUID;

public final class ExpansionManager {
    private static final int TICK_STEP = 20;
    private static ServerBossEvent siegeBossBar = null;

    private ExpansionManager() {}

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        if (siegeBossBar != null) {
            siegeBossBar.removeAllPlayers();
            siegeBossBar = null;
        }
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        if (!(event.level instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) {
            return;
        }
        if (level.getGameTime() % TICK_STEP != 0) {
            return;
        }

        BastionSavedData data = BastionSavedData.get(level);
        BlockPos citadel = data.getCitadelPos();
        if (citadel == null) {
            clearBossBar();
            return;
        }

        if (level.isLoaded(citadel) && !level.getBlockState(citadel).is(ModBlocks.CITADEL_BANNER.get())) {
            data.setCitadelPos(null);
            clearBossBar();
            return;
        }

        boolean playerNearCitadel = false;
        for (ServerPlayer sp : level.players()) {
            if (sp.blockPosition().distSqr(citadel) <= 180.0D * 180.0D) {
                playerNearCitadel = true;
                break;
            }
        }
        if (!playerNearCitadel) {
            if (siegeBossBar != null) siegeBossBar.removeAllPlayers();
            return;
        }

        tickScouts(level, citadel, data);

        if (data.isSiegeActive()) {
            tickActiveSiege(level, citadel, data);
            return;
        } else {
            clearBossBar();
        }

        int scoutTicks = data.getTicksSinceLastScout() + TICK_STEP;
        if (scoutTicks >= BastionConfig.SCOUT_INTERVAL_TICKS.get()) {
            if (data.getScouts().isEmpty()) {
                int minD = Math.max(40, BastionConfig.CITADEL_RADIUS.get() - 5);
                int maxD = minD + 30;
                BastionSavedData.ScoutRecord spawned = ScoutPartySpawner.trySpawnScoutParty(level, citadel, minD, maxD);
                if (spawned != null) {
                    data.addScout(spawned);
                }
            }
            data.setTicksSinceLastScout(0);
        } else {
            data.setTicksSinceLastScout(scoutTicks);
        }

        int pulseTicks = data.getTicksSinceThreatPulse() + TICK_STEP;
        if (pulseTicks >= 1200) {
            data.setTicksSinceThreatPulse(0);
            int gainPerCamp = BastionConfig.THREAT_GAIN_PER_CAMP_MINUTE.get();
            if (!data.getCamps().isEmpty()) {
                int totalGain = 0;
                for (BastionSavedData.CampRecord camp : data.getCamps()) {
                    camp.addStrength(gainPerCamp);
                    totalGain += gainPerCamp;
                }
                data.addThreat(totalGain);
            } else {
                data.addThreat(1);
            }
        } else {
            data.setTicksSinceThreatPulse(pulseTicks);
        }

        int campCheck = data.getTicksSinceLastCampCheck() + TICK_STEP;
        if (campCheck >= 600) {
            data.setTicksSinceLastCampCheck(0);
            if (data.getThreat() >= 40 && data.getCamps().size() < BastionConfig.MAX_ACTIVE_CAMPS.get()) {
                CampBuilder.tryBuildForwardCamp(level, citadel, data);
            }
        } else {
            data.setTicksSinceLastCampCheck(campCheck);
        }

        if (data.getThreat() >= 100 && !data.getCamps().isEmpty()) {
            BastionSavedData.CampRecord sourceCamp = data.getCamps().get(0);
            launchSiege(level, citadel, sourceCamp.center(), data);
        }
    }

    private static void tickScouts(ServerLevel level, BlockPos citadel, BastionSavedData data) {
        Iterator<BastionSavedData.ScoutRecord> it = data.getScouts().iterator();
        while (it.hasNext()) {
            BastionSavedData.ScoutRecord scout = it.next();
            scout.addAge(TICK_STEP);

            int aliveRaiders = 0;
            for (UUID id : scout.raiderIds()) {
                Entity e = level.getEntity(id);
                if (e != null && e.isAlive()) {
                    aliveRaiders++;
                }
            }

            if (aliveRaiders == 0) {
                int drop = 15;
                data.addThreat(-drop);
                for (ServerPlayer sp : level.players()) {
                    if (sp.blockPosition().distSqr(citadel) < 180.0D * 180.0D) {
                        sp.sendSystemMessage(Component.translatable("msg.bastionbanner.scout.defeated", drop));
                        FactionHelper.changeReputation(sp, 12);
                    }
                }
                it.remove();
                data.setDirty();
            } else if (scout.ageTicks() >= 12000) {
                for (UUID id : scout.raiderIds()) {
                    Entity e = level.getEntity(id);
                    if (e != null) e.discard();
                }
                if (scout.donkeyId() != null) {
                    Entity d = level.getEntity(scout.donkeyId());
                    if (d != null && d.getPassengers().isEmpty()) {
                        d.discard();
                    }
                }
                int rise = 18;
                data.addThreat(rise);
                for (Player p : level.players()) {
                    if (p.blockPosition().distSqr(citadel) < 180.0D * 180.0D) {
                        p.sendSystemMessage(Component.translatable("msg.bastionbanner.scout.escaped", rise));
                    }
                }
                it.remove();
                data.setDirty();
            }
        }
    }

    public static void launchSiege(ServerLevel level, BlockPos citadel, BlockPos directionPos, BastionSavedData data) {
        data.startSiege(directionPos);
        Component dir = DirectionUtil.getDirectionComponent(citadel, directionPos);

        level.playSound(null, citadel, SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 3.0F, 0.9F);
        for (ServerPlayer sp : level.players()) {
            if (sp.blockPosition().distSqr(citadel) <= 180.0D * 180.0D) {
                sp.sendSystemMessage(Component.translatable("msg.bastionbanner.siege.started", dir));
            }
        }
    }

    private static void tickActiveSiege(ServerLevel level, BlockPos citadel, BastionSavedData data) {
        Iterator<UUID> it = data.getSiegeRaiders().iterator();
        while (it.hasNext()) {
            Entity e = level.getEntity(it.next());
            if (e == null || !e.isAlive()) {
                it.remove();
                data.setDirty();
            }
        }

        int alive = data.getSiegeRaiders().size();
        int wave = data.getSiegeWave();

        if (siegeBossBar == null) {
            siegeBossBar = new ServerBossEvent(
                    Component.translatable("msg.bastionbanner.siege.bossbar", Math.max(1, wave), 3, alive),
                    BossEvent.BossBarColor.RED,
                    BossEvent.BossBarOverlay.NOTCHED_10
            );
        }
        siegeBossBar.setName(Component.translatable("msg.bastionbanner.siege.bossbar", Math.max(1, wave), 3, alive));
        float progress = wave == 0 ? 1.0F : Math.min(1.0F, Math.max(0.05F, alive / (float) (4 + wave * 3)));
        siegeBossBar.setProgress(progress);

        for (ServerPlayer sp : level.players()) {
            if (sp.blockPosition().distSqr(citadel) <= 128.0D * 128.0D) {
                siegeBossBar.addPlayer(sp);
            } else {
                siegeBossBar.removePlayer(sp);
            }
        }

        if (alive == 0) {
            int cd = data.getSiegeWaveCooldown() - TICK_STEP;
            if (cd > 0) {
                data.setSiegeWaveCooldown(cd);
                return;
            }
            if (wave >= 3) {
                data.endSiege();
                data.setThreat(0);
                clearBossBar();
                level.playSound(null, citadel, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.NEUTRAL, 1.5F, 1.0F);
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER, citadel.getX() + 0.5D, citadel.getY() + 2.0D, citadel.getZ() + 0.5D, 30, 2.0D, 1.0D, 2.0D, 0.05D);
                for (ServerPlayer sp : level.players()) {
                    if (sp.blockPosition().distSqr(citadel) <= 160.0D * 160.0D) {
                        sp.sendSystemMessage(Component.translatable("msg.bastionbanner.siege.victory"));
                        sp.addEffect(new MobEffectInstance(MobEffects.HERO_OF_THE_VILLAGE, 6000, 0));
                        FactionHelper.changeReputation(sp, 35);
                    }
                }
                return;
            }

            int nextWave = wave + 1;
            data.setSiegeWave(nextWave);
            data.setSiegeWaveCooldown(160);
            BlockPos dirPos = data.getSiegeDirectionPos() != null ? data.getSiegeDirectionPos() : citadel.east(80);
            spawnSiegeWave(level, citadel, dirPos, nextWave, data);
        }
    }

    private static void spawnSiegeWave(ServerLevel level, BlockPos citadel, BlockPos dirPos, int wave, BastionSavedData data) {
        RandomSource rand = level.getRandom();
        double dx = dirPos.getX() - citadel.getX();
        double dz = dirPos.getZ() - citadel.getZ();
        double len = Math.max(1.0D, Math.sqrt(dx * dx + dz * dz));
        double ux = dx / len;
        double uz = dz / len;

        int spawnDist = Math.max(58, BastionConfig.CITADEL_RADIUS.get() + 10);
        int baseX = citadel.getX() + (int) Math.round(ux * spawnDist);
        int baseZ = citadel.getZ() + (int) Math.round(uz * spawnDist);

        int pillagers = 3 + wave;
        int vindicators = wave;
        boolean hasWitch = (wave >= 2);
        boolean hasEvoker = (wave >= 3);
        boolean hasRavager = (wave >= 3);

        for (int i = 0; i < pillagers; i++) {
            Pillager p = EntityType.PILLAGER.create(level);
            if (p != null) {
                placeSiegeMob(level, p, baseX, baseZ, citadel, rand, false);
                p.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.CROSSBOW));
                p.setPatrolLeader(false);
                p.setCanJoinRaid(false);
                data.getSiegeRaiders().add(p.getUUID());
            }
        }

        for (int i = 0; i < vindicators; i++) {
            Vindicator v = EntityType.VINDICATOR.create(level);
            if (v != null) {
                placeSiegeMob(level, v, baseX, baseZ, citadel, rand, true);
                v.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_AXE));
                v.setPatrolLeader(false);
                v.setCanJoinRaid(false);
                data.getSiegeRaiders().add(v.getUUID());
            }
        }

        if (hasWitch) {
            Witch w = EntityType.WITCH.create(level);
            if (w != null) {
                placeSiegeMob(level, w, baseX, baseZ, citadel, rand, false);
                w.setCanJoinRaid(false);
                data.getSiegeRaiders().add(w.getUUID());
            }
        }

        if (hasEvoker) {
            Evoker ev = EntityType.EVOKER.create(level);
            if (ev != null) {
                placeSiegeMob(level, ev, baseX, baseZ, citadel, rand, false);
                ev.setCanJoinRaid(false);
                data.getSiegeRaiders().add(ev.getUUID());
            }
        }

        if (hasRavager) {
            Ravager rav = EntityType.RAVAGER.create(level);
            if (rav != null) {
                placeSiegeMob(level, rav, baseX, baseZ, citadel, rand, false);
                rav.setCanJoinRaid(false);
                data.getSiegeRaiders().add(rav.getUUID());
            }
        }

        data.setDirty();
        Component dir = DirectionUtil.getDirectionComponent(citadel, dirPos);
        level.playSound(null, citadel, SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 2.5F, 0.95F + wave * 0.05F);
        for (ServerPlayer sp : level.players()) {
            if (sp.blockPosition().distSqr(citadel) <= 180.0D * 180.0D) {
                sp.sendSystemMessage(Component.translatable("msg.bastionbanner.siege.wave", wave, 3, dir));
            }
        }
    }

    private static void placeSiegeMob(ServerLevel level, Mob mob, int baseX, int baseZ, BlockPos citadel, RandomSource rand, boolean isSapper) {
        int x = baseX + rand.nextInt(13) - 6;
        int z = baseZ + rand.nextInt(13) - 6;
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        mob.moveTo(x + 0.5D, y, z + 0.5D, rand.nextFloat() * 360.0F, 0.0F);
        mob.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        mob.setPersistenceRequired();
        mob.goalSelector.addGoal(4, new SiegeRaiderGoals.SiegeMarchGoal(mob, citadel, 1.05D));
        if (isSapper) {
            mob.goalSelector.addGoal(1, new SiegeRaiderGoals.BreakGateGoal(mob));
        }
        level.addFreshEntity(mob);
    }

    private static void clearBossBar() {
        if (siegeBossBar != null) {
            siegeBossBar.removeAllPlayers();
            siegeBossBar = null;
        }
    }
}
