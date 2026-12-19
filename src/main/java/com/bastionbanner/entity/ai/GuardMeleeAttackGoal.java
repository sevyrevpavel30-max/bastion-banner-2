package com.bastionbanner.entity.ai;

import com.bastionbanner.entity.GuardEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;

public class GuardMeleeAttackGoal extends MeleeAttackGoal {
    private final GuardEntity guard;

    public GuardMeleeAttackGoal(GuardEntity guard, double speedModifier, boolean followingTargetEvenIfNotSeen) {
        super(guard, speedModifier, followingTargetEvenIfNotSeen);
        this.guard = guard;
    }

    @Override
    public boolean canUse() {
        if (this.guard.isHoldingRangedWeapon()) {
            return false;
        }
        if (this.guard.isHoldPost()) {
            LivingEntity target = this.guard.getTarget();
            BlockPos post = this.guard.getPostPos();
            if (target == null || (post != null && target.blockPosition().distSqr(post) > 49.0D)) {
                return false;
            }
        }
        return super.canUse();
    }

    @Override
    public boolean canContinueToUse() {
        if (this.guard.isHoldingRangedWeapon()) {
            return false;
        }
        if (this.guard.isHoldPost()) {
            LivingEntity target = this.guard.getTarget();
            BlockPos post = this.guard.getPostPos();
            if (target == null || (post != null && target.blockPosition().distSqr(post) > 64.0D)) {
                return false;
            }
        }
        return super.canContinueToUse();
    }
}
