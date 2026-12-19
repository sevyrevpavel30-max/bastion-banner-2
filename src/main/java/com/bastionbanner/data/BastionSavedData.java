package com.bastionbanner.data;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.saveddata.SavedData;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class BastionSavedData extends SavedData {
    private static final String DATA_NAME = "bastionbanner_world_state";

    public static class CampRecord {
        private final BlockPos center;
        private final BlockPos bannerPos;
        private int strength;

        public CampRecord(BlockPos center, BlockPos bannerPos, int strength) {
            this.center = center;
            this.bannerPos = bannerPos;
            this.strength = Mth.clamp(strength, 0, 100);
        }

        public BlockPos center() { return center; }
        public BlockPos bannerPos() { return bannerPos; }
        public int strength() { return strength; }
        public void addStrength(int delta) { this.strength = Mth.clamp(this.strength + delta, 0, 100); }
    }

    public static class ScoutRecord {
        private final BlockPos spawnPos;
        private final List<UUID> raiderIds;
        private final UUID donkeyId;
        private int ageTicks;

        public ScoutRecord(BlockPos spawnPos, List<UUID> raiderIds, @Nullable UUID donkeyId, int ageTicks) {
            this.spawnPos = spawnPos;
            this.raiderIds = new ArrayList<>(raiderIds);
            this.donkeyId = donkeyId;
            this.ageTicks = ageTicks;
        }

        public BlockPos spawnPos() { return spawnPos; }
        public List<UUID> raiderIds() { return raiderIds; }
        @Nullable public UUID donkeyId() { return donkeyId; }
        public int ageTicks() { return ageTicks; }
        public void addAge(int ticks) { this.ageTicks += ticks; }
    }

    @Nullable
    private BlockPos citadelPos = null;
    private int threat = 0;
    private int ticksSinceLastScout = 0;
    private int ticksSinceLastCampCheck = 0;
    private int ticksSinceThreatPulse = 0;

    private final List<CampRecord> camps = new ArrayList<>();
    private final List<ScoutRecord> scouts = new ArrayList<>();

    // Siege state
    private boolean siegeActive = false;
    private int siegeWave = 0;
    private int siegeWaveCooldown = 0;
    @Nullable
    private BlockPos siegeDirectionPos = null;
    private final List<UUID> siegeRaiders = new ArrayList<>();

    // 2.0 Faction Reputation (-100 = Raiders, +100 = Villagers/Citadel)
    private final Map<UUID, Integer> playerReputation = new HashMap<>();
    private final Map<UUID, Long> lastHornSummonTick = new HashMap<>();
    private final Map<UUID, Long> lastHornRallyTick = new HashMap<>();

    public static BastionSavedData get(ServerLevel level) {
        ServerLevel overworld = level.getServer().overworld();
        return overworld.getDataStorage().computeIfAbsent(BastionSavedData::load, BastionSavedData::new, DATA_NAME);
    }

    public int getReputation(UUID playerId) {
        return this.playerReputation.getOrDefault(playerId, 0);
    }

    public int setReputation(UUID playerId, int value) {
        int clamped = Mth.clamp(value, -100, 100);
        this.playerReputation.put(playerId, clamped);
        this.setDirty();
        return clamped;
    }

    public int addReputation(UUID playerId, int delta) {
        return setReputation(playerId, getReputation(playerId) + delta);
    }

    public long getLastHornSummonTick(UUID playerId) {
        return this.lastHornSummonTick.getOrDefault(playerId, -999999L);
    }

    public void setLastHornSummonTick(UUID playerId, long tick) {
        this.lastHornSummonTick.put(playerId, tick);
        this.setDirty();
    }

    public long getLastHornRallyTick(UUID playerId) {
        return this.lastHornRallyTick.getOrDefault(playerId, -999999L);
    }

    public void setLastHornRallyTick(UUID playerId, long tick) {
        this.lastHornRallyTick.put(playerId, tick);
        this.setDirty();
    }

    @Nullable
    public BlockPos getCitadelPos() { return citadelPos; }

    public void setCitadelPos(@Nullable BlockPos pos) {
        this.citadelPos = pos;
        this.setDirty();
    }

    public int getThreat() { return threat; }

    public void setThreat(int value) {
        this.threat = Mth.clamp(value, 0, 100);
        this.setDirty();
    }

    public void addThreat(int delta) {
        setThreat(this.threat + delta);
    }

    public int getTicksSinceLastScout() { return ticksSinceLastScout; }
    public void setTicksSinceLastScout(int v) { this.ticksSinceLastScout = v; this.setDirty(); }

    public int getTicksSinceLastCampCheck() { return ticksSinceLastCampCheck; }
    public void setTicksSinceLastCampCheck(int v) { this.ticksSinceLastCampCheck = v; this.setDirty(); }

    public int getTicksSinceThreatPulse() { return ticksSinceThreatPulse; }
    public void setTicksSinceThreatPulse(int v) { this.ticksSinceThreatPulse = v; this.setDirty(); }

    public List<CampRecord> getCamps() { return camps; }

    public void addCamp(CampRecord camp) {
        this.camps.add(camp);
        this.setDirty();
    }

    public boolean removeCampByBanner(BlockPos bannerPos) {
        Iterator<CampRecord> it = this.camps.iterator();
        while (it.hasNext()) {
            if (it.next().bannerPos().equals(bannerPos)) {
                it.remove();
                this.setDirty();
                return true;
            }
        }
        return false;
    }

    public List<ScoutRecord> getScouts() { return scouts; }

    public void addScout(ScoutRecord scout) {
        this.scouts.add(scout);
        this.setDirty();
    }

    public boolean isSiegeActive() { return siegeActive; }
    public int getSiegeWave() { return siegeWave; }
    public int getSiegeWaveCooldown() { return siegeWaveCooldown; }
    @Nullable public BlockPos getSiegeDirectionPos() { return siegeDirectionPos; }
    public List<UUID> getSiegeRaiders() { return siegeRaiders; }

    public void startSiege(BlockPos directionPos) {
        this.siegeActive = true;
        this.siegeWave = 0;
        this.siegeWaveCooldown = 20;
        this.siegeDirectionPos = directionPos;
        this.siegeRaiders.clear();
        this.setDirty();
    }

    public void setSiegeWave(int wave) {
        this.siegeWave = wave;
        this.setDirty();
    }

    public void setSiegeWaveCooldown(int ticks) {
        this.siegeWaveCooldown = ticks;
        this.setDirty();
    }

    public void endSiege() {
        this.siegeActive = false;
        this.siegeWave = 0;
        this.siegeWaveCooldown = 0;
        this.siegeDirectionPos = null;
        this.siegeRaiders.clear();
        this.setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        if (this.citadelPos != null) {
            tag.putInt("CitadelX", this.citadelPos.getX());
            tag.putInt("CitadelY", this.citadelPos.getY());
            tag.putInt("CitadelZ", this.citadelPos.getZ());
        }
        tag.putInt("Threat", this.threat);
        tag.putInt("TicksScout", this.ticksSinceLastScout);
        tag.putInt("TicksCamp", this.ticksSinceLastCampCheck);
        tag.putInt("TicksPulse", this.ticksSinceThreatPulse);

        ListTag campList = new ListTag();
        for (CampRecord c : this.camps) {
            CompoundTag ct = new CompoundTag();
            ct.putInt("CX", c.center().getX());
            ct.putInt("CY", c.center().getY());
            ct.putInt("CZ", c.center().getZ());
            ct.putInt("BX", c.bannerPos().getX());
            ct.putInt("BY", c.bannerPos().getY());
            ct.putInt("BZ", c.bannerPos().getZ());
            ct.putInt("Str", c.strength());
            campList.add(ct);
        }
        tag.put("Camps", campList);

        ListTag scoutList = new ListTag();
        for (ScoutRecord s : this.scouts) {
            CompoundTag st = new CompoundTag();
            st.putInt("SX", s.spawnPos().getX());
            st.putInt("SY", s.spawnPos().getY());
            st.putInt("SZ", s.spawnPos().getZ());
            st.putInt("Age", s.ageTicks());
            if (s.donkeyId() != null) {
                st.putUUID("Donkey", s.donkeyId());
            }
            ListTag rIds = new ListTag();
            for (UUID id : s.raiderIds()) {
                CompoundTag ut = new CompoundTag();
                ut.putUUID("Id", id);
                rIds.add(ut);
            }
            st.put("Raiders", rIds);
            scoutList.add(st);
        }
        tag.put("Scouts", scoutList);

        tag.putBoolean("SiegeActive", this.siegeActive);
        tag.putInt("SiegeWave", this.siegeWave);
        tag.putInt("SiegeCD", this.siegeWaveCooldown);
        if (this.siegeDirectionPos != null) {
            tag.putInt("SiegeDirX", this.siegeDirectionPos.getX());
            tag.putInt("SiegeDirY", this.siegeDirectionPos.getY());
            tag.putInt("SiegeDirZ", this.siegeDirectionPos.getZ());
        }
        ListTag srList = new ListTag();
        for (UUID id : this.siegeRaiders) {
            CompoundTag ut = new CompoundTag();
            ut.putUUID("Id", id);
            srList.add(ut);
        }
        tag.put("SiegeRaiders", srList);

        ListTag repList = new ListTag();
        for (Map.Entry<UUID, Integer> entry : this.playerReputation.entrySet()) {
            CompoundTag rt = new CompoundTag();
            rt.putUUID("Player", entry.getKey());
            rt.putInt("Rep", entry.getValue());
            repList.add(rt);
        }
        tag.put("Reputations", repList);

        return tag;
    }

    public static BastionSavedData load(CompoundTag tag) {
        BastionSavedData data = new BastionSavedData();
        if (tag.contains("CitadelX")) {
            data.citadelPos = new BlockPos(tag.getInt("CitadelX"), tag.getInt("CitadelY"), tag.getInt("CitadelZ"));
        }
        data.threat = tag.getInt("Threat");
        data.ticksSinceLastScout = tag.getInt("TicksScout");
        data.ticksSinceLastCampCheck = tag.getInt("TicksCamp");
        data.ticksSinceThreatPulse = tag.getInt("TicksPulse");

        if (tag.contains("Camps", Tag.TAG_LIST)) {
            ListTag list = tag.getList("Camps", Tag.TAG_COMPOUND);
            for (int i = 0; i < list.size(); i++) {
                CompoundTag ct = list.getCompound(i);
                data.camps.add(new CampRecord(
                        new BlockPos(ct.getInt("CX"), ct.getInt("CY"), ct.getInt("CZ")),
                        new BlockPos(ct.getInt("BX"), ct.getInt("BY"), ct.getInt("BZ")),
                        ct.getInt("Str")
                ));
            }
        }

        if (tag.contains("Scouts", Tag.TAG_LIST)) {
            ListTag list = tag.getList("Scouts", Tag.TAG_COMPOUND);
            for (int i = 0; i < list.size(); i++) {
                CompoundTag st = list.getCompound(i);
                BlockPos sp = new BlockPos(st.getInt("SX"), st.getInt("SY"), st.getInt("SZ"));
                UUID donkeyId = st.hasUUID("Donkey") ? st.getUUID("Donkey") : null;
                List<UUID> ids = new ArrayList<>();
                ListTag rIds = st.getList("Raiders", Tag.TAG_COMPOUND);
                for (int j = 0; j < rIds.size(); j++) {
                    CompoundTag ut = rIds.getCompound(j);
                    if (ut.hasUUID("Id")) ids.add(ut.getUUID("Id"));
                }
                data.scouts.add(new ScoutRecord(sp, ids, donkeyId, st.getInt("Age")));
            }
        }

        data.siegeActive = tag.getBoolean("SiegeActive");
        data.siegeWave = tag.getInt("SiegeWave");
        data.siegeWaveCooldown = tag.getInt("SiegeCD");
        if (tag.contains("SiegeDirX")) {
            data.siegeDirectionPos = new BlockPos(tag.getInt("SiegeDirX"), tag.getInt("SiegeDirY"), tag.getInt("SiegeDirZ"));
        }
        if (tag.contains("SiegeRaiders", Tag.TAG_LIST)) {
            ListTag srList = tag.getList("SiegeRaiders", Tag.TAG_COMPOUND);
            for (int i = 0; i < srList.size(); i++) {
                CompoundTag ut = srList.getCompound(i);
                if (ut.hasUUID("Id")) data.siegeRaiders.add(ut.getUUID("Id"));
            }
        }
        if (tag.contains("Reputations", Tag.TAG_LIST)) {
            ListTag repList = tag.getList("Reputations", Tag.TAG_COMPOUND);
            for (int i = 0; i < repList.size(); i++) {
                CompoundTag rt = repList.getCompound(i);
                if (rt.hasUUID("Player")) {
                    data.playerReputation.put(rt.getUUID("Player"), Mth.clamp(rt.getInt("Rep"), -100, 100));
                }
            }
        }
        return data;
    }
}
