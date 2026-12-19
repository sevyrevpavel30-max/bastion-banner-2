package com.bastionbanner.entity.ai;

import com.bastionbanner.entity.GuardEntity;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;

import java.util.EnumSet;

public class GuardRangedAttackGoal extends Goal {
    private final GuardEntity guard;
    private final double speedModifier;
    private final float attackRadiusSqr;
    private int attackCooldown = -1;
    private int seeTime = 0;
    private int chargeTicks = 0;

    public GuardRangedAttackGoal(GuardEntity guard, double speedModifier, float attackRadius) {
        this.guard = guard;
        this.speedModifier = speedModifier;
        this.attackRadiusSqr = attackRadius * attackRadius;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        return this.guard.getTarget() != null && this.guard.isHoldingRangedWeapon();
    }

    @Override
    public boolean canContinueToUse() {
        return (this.canUse() || !this.guard.getNavigation().isDone()) && this.guard.isHoldingRangedWeapon();
    }

    @Override
    public void start() {
        this.guard.setAggressive(true);
    }

    @Override
    public void stop() {
        this.guard.setAggressive(false);
        this.guard.stopUsingItem();
        this.guard.setChargingCrossbow(false);
        this.seeTime = 0;
        this.attackCooldown = -1;
        this.chargeTicks = 0;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        LivingEntity target = this.guard.getTarget();
        if (target == null) {
            return;
        }
        double distSq = this.guard.distanceToSqr(target.getX(), target.getY(), target.getZ());
        boolean canSee = this.guard.getSensing().hasLineOfSight(target);

        if (canSee) {
            this.seeTime++;
        } else {
            this.seeTime = 0;
        }

        // Movement: Hold Post guards stay safely on castle walls/towers
        if (this.guard.isHoldPost()) {
            this.guard.getNavigation().stop();
        } else if (distSq <= this.attackRadiusSqr && this.seeTime >= 10) {
            this.guard.getNavigation().stop();
        } else {
            this.guard.getNavigation().moveTo(target, this.speedModifier);
        }

        this.guard.getLookControl().setLookAt(target, 30.0F, 30.0F);

        boolean isCrossbow = this.guard.getMainHandItem().getItem() instanceof CrossbowItem;
        if (isCrossbow) {
            tickCrossbow(target, distSq, canSee);
        } else {
            tickBow(target, distSq, canSee);
        }
    }

    private void tickBow(LivingEntity target, double distSq, boolean canSee) {
        if (this.guard.isUsingItem()) {
            if (!canSee && this.seeTime < -40) {
                this.guard.stopUsingItem();
            } else if (canSee) {
                int used = this.guard.getTicksUsingItem();
                if (used >= 20) {
                    this.guard.stopUsingItem();
                    this.guard.performRangedAttack(target, BowItem.getPowerForTime(used));
                    this.attackCooldown = 22;
                }
            }
        } else if (--this.attackCooldown <= 0 && canSee && distSq <= this.attackRadiusSqr) {
            this.guard.startUsingItem(InteractionHand.MAIN_HAND);
        }
    }

    private void tickCrossbow(LivingEntity target, double distSq, boolean canSee) {
        if (this.attackCooldown > 0) {
            this.attackCooldown--;
            this.guard.setChargingCrossbow(false);
            return;
        }
        if (canSee && distSq <= this.attackRadiusSqr) {
            if (this.chargeTicks < 24) {
                this.guard.setChargingCrossbow(true);
                this.chargeTicks++;
            } else {
                this.guard.setChargingCrossbow(false);
                this.guard.performRangedAttack(target, 1.0F);
                this.chargeTicks = 0;
                this.attackCooldown = 28;
            }
        } else {
            this.guard.setChargingCrossbow(false);
            this.chargeTicks = 0;
        }
    }
}
