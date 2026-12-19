package com.bastionbanner.world;

import com.bastionbanner.config.BastionConfig;
import com.bastionbanner.data.BastionSavedData;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

public final class FactionHelper {
    private FactionHelper() {}

    public static int getReputation(ServerPlayer player) {
        if (!(player.level() instanceof ServerLevel sl)) {
            return 0;
        }
        return BastionSavedData.get(sl).getReputation(player.getUUID());
    }

    public static boolean isRaiderAlly(ServerPlayer player) {
        return getReputation(player) <= BastionConfig.RAIDER_TRUCE_THRESHOLD.get();
    }

    public static boolean isRaiderWarlord(ServerPlayer player) {
        return getReputation(player) <= BastionConfig.RAIDER_WARLORD_THRESHOLD.get();
    }

    public static boolean isCitadelChampion(ServerPlayer player) {
        return getReputation(player) >= BastionConfig.CITADEL_CHAMPION_THRESHOLD.get();
    }

    public static Component getRankComponent(int rep) {
        if (rep >= BastionConfig.CITADEL_CHAMPION_THRESHOLD.get()) {
            return Component.translatable("rank.bastionbanner.citadel_champion");
        }
        if (rep >= 20) {
            return Component.translatable("rank.bastionbanner.citadel_friend");
        }
        if (rep <= BastionConfig.RAIDER_WARLORD_THRESHOLD.get()) {
            return Component.translatable("rank.bastionbanner.raider_warlord");
        }
        if (rep <= BastionConfig.RAIDER_TRUCE_THRESHOLD.get()) {
            return Component.translatable("rank.bastionbanner.raider_ally");
        }
        return Component.translatable("rank.bastionbanner.neutral");
    }

    public static void changeReputation(ServerPlayer player, int delta) {
        if (delta == 0 || !(player.level() instanceof ServerLevel sl)) {
            return;
        }
        BastionSavedData data = BastionSavedData.get(sl);
        int oldRep = data.getReputation(player.getUUID());
        int newRep = data.addReputation(player.getUUID(), delta);
        if (newRep == oldRep) {
            return;
        }

        String sign = delta > 0 ? "+" + delta : String.valueOf(delta);
        Component rank = getRankComponent(newRep);
        player.displayClientMessage(Component.translatable("msg.bastionbanner.rep.changed", sign, newRep, rank), true);

        int truce = BastionConfig.RAIDER_TRUCE_THRESHOLD.get();
        int warlord = BastionConfig.RAIDER_WARLORD_THRESHOLD.get();
        int champion = BastionConfig.CITADEL_CHAMPION_THRESHOLD.get();

        if (oldRep > truce && newRep <= truce) {
            player.sendSystemMessage(Component.translatable("msg.bastionbanner.rep.unlock_truce"));
        }
        if (oldRep > warlord && newRep <= warlord) {
            player.sendSystemMessage(Component.translatable("msg.bastionbanner.rep.unlock_warlord"));
        }
        if (oldRep < champion && newRep >= champion) {
            player.sendSystemMessage(Component.translatable("msg.bastionbanner.rep.unlock_champion"));
        }
    }
}
