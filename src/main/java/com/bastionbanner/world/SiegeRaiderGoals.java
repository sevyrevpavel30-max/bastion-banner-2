package com.bastionbanner.world;

import com.bastionbanner.config.BastionConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.StainedGlassPaneBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.EnumSet;

public final class SiegeRaiderGoals {
    private SiegeRaiderGoals() {}

    /**
     * Marches siege raiders steadily toward the Citadel Banner from their camp direction.
     */
    public static class SiegeMarchGoal extends Goal {
        private final Mob mob;
        private final BlockPos targetPos;
        private final double speed;
        private int repathTicks = 0;

        public SiegeMarchGoal(Mob mob, BlockPos targetPos, double speed) {
            this.mob = mob;
            this.targetPos = targetPos;
            this.speed = speed;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return this.mob.getTarget() == null && this.mob.blockPosition().distSqr(this.targetPos) > 100.0D;
        }

        @Override
        public boolean canContinueToUse() {
            return this.mob.getTarget() == null && this.mob.blockPosition().distSqr(this.targetPos) > 64.0D;
        }

        @Override
        public void tick() {
            if (--this.repathTicks <= 0) {
                this.repathTicks = 30;
                this.mob.getNavigation().moveTo(this.targetPos.getX() + 0.5D, this.targetPos.getY(), this.targetPos.getZ() + 0.5D, this.speed);
            }
        }
    }

    /**
     * Allows Vindicator Sappers during a siege to breach ONLY wooden doors, fence gates,
     * wooden fences, and glass panes — never stone walls, bricks, planks, or chests.
     */
    public static class BreakGateGoal extends Goal {
        private final Mob mob;
        private BlockPos targetBlock = null;
        private int breakTicks = 0;

        public BreakGateGoal(Mob mob) {
            this.mob = mob;
        }

        @Override
        public boolean canUse() {
            if (!BastionConfig.ALLOW_SAPPER_GATE_BREACHING.get()) {
                return false;
            }
            if (this.mob.tickCount % 15 != 0) {
                return false;
            }
            this.targetBlock = findBreachableBlock();
            return this.targetBlock != null;
        }

        @Override
        public boolean canContinueToUse() {
            return this.targetBlock != null
                    && isSafeBreachable(this.mob.level().getBlockState(this.targetBlock))
                    && this.mob.blockPosition().distSqr(this.targetBlock) <= 9.0D;
        }

        @Override
        public void start() {
            this.breakTicks = 0;
        }

        @Override
        public void stop() {
            this.targetBlock = null;
            this.breakTicks = 0;
        }

        @Override
        public void tick() {
            if (this.targetBlock == null) return;
            this.mob.getLookControl().setLookAt(this.targetBlock.getX() + 0.5D, this.targetBlock.getY() + 0.5D, this.targetBlock.getZ() + 0.5D);
            this.breakTicks++;
            if (this.breakTicks % 15 == 0) {
                this.mob.swing(this.mob.getUsedItemHand());
                this.mob.level().playSound(null, this.targetBlock, SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, SoundSource.HOSTILE, 0.85F, 0.9F);
            }
            if (this.breakTicks >= 45) {
                Level level = this.mob.level();
                if (isSafeBreachable(level.getBlockState(this.targetBlock))) {
                    level.destroyBlock(this.targetBlock, true, this.mob);
                    level.playSound(null, this.targetBlock, SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, SoundSource.HOSTILE, 1.0F, 0.95F);
                }
                this.targetBlock = null;
            }
        }

        private BlockPos findBreachableBlock() {
            BlockPos base = this.mob.blockPosition();
            Level level = this.mob.level();
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dz == 0) continue;
                    for (int dy = 0; dy <= 1; dy++) {
                        BlockPos p = base.offset(dx, dy, dz);
                        if (isSafeBreachable(level.getBlockState(p))) {
                            return p;
                        }
                    }
                }
            }
            return null;
        }

        private static boolean isSafeBreachable(BlockState state) {
            return state.is(BlockTags.WOODEN_DOORS)
                    || state.getBlock() instanceof FenceGateBlock
                    || state.is(BlockTags.WOODEN_FENCES)
                    || state.is(Blocks.GLASS_PANE)
                    || state.getBlock() instanceof StainedGlassPaneBlock;
        }
    }

    /**
     * Keeps camp garrison raiders and road scouts tethered around their assigned home area.
     */
    public static class TetherToAreaGoal extends Goal {
        private final Mob mob;
        private final BlockPos anchor;
        private final double maxRadiusSq;

        public TetherToAreaGoal(Mob mob, BlockPos anchor, double maxRadius) {
            this.mob = mob;
            this.anchor = anchor;
            this.maxRadiusSq = maxRadius * maxRadius;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return this.mob.getTarget() == null && this.mob.blockPosition().distSqr(this.anchor) > this.maxRadiusSq;
        }

        @Override
        public void start() {
            this.mob.getNavigation().moveTo(this.anchor.getX() + 0.5D, this.anchor.getY(), this.anchor.getZ() + 0.5D, 0.95D);
        }
    }
}
