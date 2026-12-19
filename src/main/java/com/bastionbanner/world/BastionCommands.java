package com.bastionbanner.world;

import com.bastionbanner.config.BastionConfig;
import com.bastionbanner.data.BastionSavedData;
import com.bastionbanner.entity.GuardEntity;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

public final class BastionCommands {
    private BastionCommands() {}

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(
                Commands.literal("bastion")
                        .requires(src -> src.hasPermission(2))
                        .then(Commands.literal("status").executes(ctx -> {
                            ServerLevel level = ctx.getSource().getLevel().getServer().overworld();
                            BastionSavedData data = BastionSavedData.get(level);
                            if (ctx.getSource().getEntity() instanceof ServerPlayer sp) {
                                int rep = FactionHelper.getReputation(sp);
                                ctx.getSource().sendSuccess(() -> Component.translatable("msg.bastionbanner.citadel.status_rep", rep, FactionHelper.getRankComponent(rep)), false);
                            }
                            BlockPos c = data.getCitadelPos();
                            if (c == null) {
                                ctx.getSource().sendSuccess(() -> Component.literal("§eЦитадель не установлена. Поставьте Штандарт Цитадели!"), false);
                                return 1;
                            }
                            int guards = level.getEntitiesOfClass(GuardEntity.class, new AABB(c).inflate(64.0D), GuardEntity::isAlive).size();
                            ctx.getSource().sendSuccess(() -> Component.translatable("msg.bastionbanner.citadel.status_threat", data.getThreat(), guards, data.getCamps().size()), false);
                            return 1;
                        }))
                        .then(Commands.literal("rep")
                                .then(Commands.literal("get").executes(ctx -> {
                                    ServerPlayer sp = ctx.getSource().getPlayerOrException();
                                    int rep = FactionHelper.getReputation(sp);
                                    ctx.getSource().sendSuccess(() -> Component.translatable("msg.bastionbanner.citadel.status_rep", rep, FactionHelper.getRankComponent(rep)), false);
                                    return 1;
                                }))
                                .then(Commands.literal("set")
                                        .then(Commands.argument("value", IntegerArgumentType.integer(-100, 100)).executes(ctx -> {
                                            ServerPlayer sp = ctx.getSource().getPlayerOrException();
                                            ServerLevel level = ctx.getSource().getLevel().getServer().overworld();
                                            int val = IntegerArgumentType.getInteger(ctx, "value");
                                            int clamped = BastionSavedData.get(level).setReputation(sp.getUUID(), val);
                                            ctx.getSource().sendSuccess(() -> Component.translatable("msg.bastionbanner.citadel.status_rep", clamped, FactionHelper.getRankComponent(clamped)), false);
                                            return 1;
                                        }))))
                        .then(Commands.literal("spawn_scout").executes(ctx -> {
                            ServerLevel level = ctx.getSource().getLevel().getServer().overworld();
                            BastionSavedData data = BastionSavedData.get(level);
                            BlockPos anchor = data.getCitadelPos() != null ? data.getCitadelPos() : BlockPos.containing(ctx.getSource().getPosition());
                            BastionSavedData.ScoutRecord rec = ScoutPartySpawner.trySpawnScoutParty(level, anchor, 35, 65);
                            if (rec != null) {
                                data.addScout(rec);
                                ctx.getSource().sendSuccess(() -> Component.literal("§aОтряд разведчиков с ослом заспавнен!"), false);
                            } else {
                                ctx.getSource().sendFailure(Component.literal("Не удалось найти ровную точку для спавна."));
                            }
                            return 1;
                        }))
                        .then(Commands.literal("spawn_camp")
                                .executes(ctx -> spawnCampCmd(ctx.getSource(), -1))
                                .then(Commands.argument("variant", IntegerArgumentType.integer(1, 2)).executes(ctx -> {
                                    int v = IntegerArgumentType.getInteger(ctx, "variant") - 1;
                                    return spawnCampCmd(ctx.getSource(), v);
                                })))
                        .then(Commands.literal("start_siege").executes(ctx -> {
                            ServerLevel level = ctx.getSource().getLevel().getServer().overworld();
                            BastionSavedData data = BastionSavedData.get(level);
                            BlockPos citadel = data.getCitadelPos();
                            if (citadel == null) {
                                ctx.getSource().sendFailure(Component.literal("Сначала поставьте Штандарт Цитадели!"));
                                return 0;
                            }
                            BlockPos dirPos = !data.getCamps().isEmpty()
                                    ? data.getCamps().get(0).center()
                                    : citadel.east(90);
                            ExpansionManager.launchSiege(level, citadel, dirPos, data);
                            return 1;
                        }))
                        .then(Commands.literal("stop_siege").executes(ctx -> {
                            ServerLevel level = ctx.getSource().getLevel().getServer().overworld();
                            BastionSavedData data = BastionSavedData.get(level);
                            data.endSiege();
                            ctx.getSource().sendSuccess(() -> Component.literal("§aОсада остановлена."), false);
                            return 1;
                        }))
                        .then(Commands.literal("set_threat")
                                .then(Commands.argument("percent", IntegerArgumentType.integer(0, 100)).executes(ctx -> {
                                    ServerLevel level = ctx.getSource().getLevel().getServer().overworld();
                                    BastionSavedData data = BastionSavedData.get(level);
                                    int val = IntegerArgumentType.getInteger(ctx, "percent");
                                    data.setThreat(val);
                                    ctx.getSource().sendSuccess(() -> Component.literal("§eУгроза осады установлена на " + val + "%."), false);
                                    return 1;
                                })))
        );
    }

    private static int spawnCampCmd(net.minecraft.commands.CommandSourceStack src, int variantIndex) {
        ServerLevel level = src.getLevel().getServer().overworld();
        BastionSavedData data = BastionSavedData.get(level);
        BlockPos anchor = data.getCitadelPos() != null ? data.getCitadelPos() : BlockPos.containing(src.getPosition());
        BastionSavedData.CampRecord rec = CampBuilder.tryBuildForwardCamp(level, anchor, data, variantIndex);
        if (rec != null) {
            src.sendSuccess(() -> Component.literal("§cПолевой лагерь построен в (" + rec.center().getX() + ", " + rec.center().getY() + ", " + rec.center().getZ() + ")!"), false);
            return 1;
        } else {
            src.sendFailure(Component.literal("Не найдена свободная природная площадка для лагеря в радиусе " + BastionConfig.CAMP_MIN_DISTANCE.get() + "-" + BastionConfig.CAMP_MAX_DISTANCE.get() + " бл."));
            return 0;
        }
    }
}
