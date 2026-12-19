package com.bastionbanner.config;

import net.minecraftforge.common.ForgeConfigSpec;

public final class BastionConfig {
    public static final ForgeConfigSpec SPEC;

    public static final ForgeConfigSpec.IntValue CITADEL_RADIUS;
    public static final ForgeConfigSpec.IntValue SCOUT_INTERVAL_TICKS;
    public static final ForgeConfigSpec.IntValue CAMP_MIN_DISTANCE;
    public static final ForgeConfigSpec.IntValue CAMP_MAX_DISTANCE;
    public static final ForgeConfigSpec.IntValue MAX_ACTIVE_CAMPS;
    public static final ForgeConfigSpec.IntValue THREAT_GAIN_PER_CAMP_MINUTE;
    public static final ForgeConfigSpec.BooleanValue ALLOW_SAPPER_GATE_BREACHING;
    public static final ForgeConfigSpec.BooleanValue ENABLE_BLACKSMITH_GOLEM_REPAIR;
    public static final ForgeConfigSpec.BooleanValue ENABLE_CLERIC_FIELD_HEALING;

    // 2.0 Factions & Dark Side
    public static final ForgeConfigSpec.IntValue RAIDER_TRUCE_THRESHOLD;
    public static final ForgeConfigSpec.IntValue RAIDER_WARLORD_THRESHOLD;
    public static final ForgeConfigSpec.IntValue CITADEL_CHAMPION_THRESHOLD;
    public static final ForgeConfigSpec.BooleanValue GUARDS_HOSTILE_TO_OUTLAWS;
    public static final ForgeConfigSpec.IntValue HORN_SUMMON_COOLDOWN_TICKS;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();

        b.push("citadel");
        CITADEL_RADIUS = b
                .comment("Protected radius (in blocks) around the Citadel Banner. Camps and sieges never spawn inside this zone.")
                .defineInRange("citadelRadius", 52, 24, 128);
        ENABLE_BLACKSMITH_GOLEM_REPAIR = b
                .comment("If true, Armorer/Weaponsmith/Toolsmith villagers repair damaged Iron Golems near them.")
                .define("enableBlacksmithGolemRepair", true);
        ENABLE_CLERIC_FIELD_HEALING = b
                .comment("If true, Cleric villagers periodically heal damaged Guards, Iron Golems, Villagers, and Citadel Champions.")
                .define("enableClericFieldHealing", true);
        b.pop();

        b.push("expansion_and_sieges");
        SCOUT_INTERVAL_TICKS = b
                .comment("Ticks between road scout party spawns with pack donkeys (24000 = 1 Minecraft day).")
                .defineInRange("scoutIntervalTicks", 30000, 2400, 144000);
        CAMP_MIN_DISTANCE = b
                .comment("Minimum distance (in blocks) from the Citadel Banner where Raider Forward Camps can be built.")
                .defineInRange("campMinDistance", 85, 55, 160);
        CAMP_MAX_DISTANCE = b
                .comment("Maximum distance (in blocks) from the Citadel Banner where Raider Forward Camps can be built.")
                .defineInRange("campMaxDistance", 145, 80, 240);
        MAX_ACTIVE_CAMPS = b
                .comment("Maximum number of simultaneous forward raider camps around the Citadel.")
                .defineInRange("maxActiveCamps", 2, 1, 5);
        THREAT_GAIN_PER_CAMP_MINUTE = b
                .comment("Threat % accumulated per real minute for each standing Raider Camp.")
                .defineInRange("threatGainPerCampMinute", 4, 1, 25);
        ALLOW_SAPPER_GATE_BREACHING = b
                .comment("If true, Vindicator Sappers during a siege can break wooden doors, fence gates, wooden fences, and glass panes (never stone walls or chests).")
                .define("allowSapperGateBreaching", true);
        b.pop();

        b.push("factions");
        RAIDER_TRUCE_THRESHOLD = b
                .comment("Reputation at or below this value makes Raiders (Pillagers, Vindicators, Evokers, Ravagers, Witches) neutral to the player.")
                .defineInRange("raiderTruceThreshold", -30, -100, -10);
        RAIDER_WARLORD_THRESHOLD = b
                .comment("Reputation at or below this value unlocks the Raider Black Market and Goat Horn warband command.")
                .defineInRange("raiderWarlordThreshold", -60, -100, -20);
        CITADEL_CHAMPION_THRESHOLD = b
                .comment("Reputation at or above this value grants Citadel Champion perks (Cleric buffs & Guard Horn rally).")
                .defineInRange("citadelChampionThreshold", 50, 10, 100);
        GUARDS_HOSTILE_TO_OUTLAWS = b
                .comment("If true, Citadel Guards will attack players who reach Raider Warlord reputation (<= raiderWarlordThreshold).")
                .define("guardsHostileToOutlaws", true);
        HORN_SUMMON_COOLDOWN_TICKS = b
                .comment("Cooldown (in ticks) before a Goat Horn can summon fresh raider reinforcements (2400 = 2 minutes). Rallying existing nearby raiders works every 15s.")
                .defineInRange("hornSummonCooldownTicks", 2400, 200, 24000);
        b.pop();

        SPEC = b.build();
    }

    private BastionConfig() {}
}
