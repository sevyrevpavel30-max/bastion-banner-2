package com.bastionbanner.world;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

public final class DirectionUtil {
    private DirectionUtil() {}

    public static Component getDirectionComponent(BlockPos from, BlockPos to) {
        double dx = to.getX() - from.getX();
        double dz = to.getZ() - from.getZ();
        double angle = Math.toDegrees(Math.atan2(dz, dx)); // 0 = East, 90 = South, -90 = North
        if (angle < 0) angle += 360.0D;

        String key;
        if (angle >= 337.5 || angle < 22.5) key = "dir.bastionbanner.east";
        else if (angle < 67.5) key = "dir.bastionbanner.southeast";
        else if (angle < 112.5) key = "dir.bastionbanner.south";
        else if (angle < 157.5) key = "dir.bastionbanner.southwest";
        else if (angle < 202.5) key = "dir.bastionbanner.west";
        else if (angle < 247.5) key = "dir.bastionbanner.northwest";
        else if (angle < 292.5) key = "dir.bastionbanner.north";
        else key = "dir.bastionbanner.northeast";

        return Component.translatable(key);
    }
}
