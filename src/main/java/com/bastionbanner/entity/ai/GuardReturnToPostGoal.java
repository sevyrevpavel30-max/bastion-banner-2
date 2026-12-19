package com.bastionbanner.entity.ai;

import com.bastionbanner.entity.GuardEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.goal.Goal;

import java.util.EnumSet;

public class GuardReturnToPostGoal extends Goal {
    private final GuardEntity guard;
    private final double speedModifier;

    public GuardReturnToPostGoal(GuardEntity guard, double speedModifier) {
        this.guard = guard;
        this.speedModifier = speedModifier;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        if (this.guard.getTarget() != null) {
            return false;
        }
        BlockPos post = this.guard.getPostPos();
        if (post == null) {
            return false;
        }
        double maxDistSq = this.guard.isHoldPost() ? 9.0D : 484.0D;
        return this.guard.blockPosition().distSqr(post) > maxDistSq;
    }

    @Override
    public boolean canContinueToUse() {
        BlockPos post = this.guard.getPostPos();
        return this.guard.getTarget() == null && post != null && this.guard.blockPosition().distSqr(post) > 4.0D && !this.guard.getNavigation().isDone();
    }

    @Override
    public void start() {
        BlockPos post = this.guard.getPostPos();
        if (post != null) {
            this.guard.getNavigation().moveTo(post.getX() + 0.5D, post.getY(), post.getZ() + 0.5D, this.speedModifier);
        }
    }
}
