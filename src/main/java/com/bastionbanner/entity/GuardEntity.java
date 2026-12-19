package com.bastionbanner.entity;

import com.bastionbanner.config.BastionConfig;
import com.bastionbanner.entity.ai.GuardMeleeAttackGoal;
import com.bastionbanner.entity.ai.GuardRangedAttackGoal;
import com.bastionbanner.entity.ai.GuardReturnToPostGoal;
import com.bastionbanner.world.FactionHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;

public class GuardEntity extends PathfinderMob implements RangedAttackMob {
    private static final EntityDataAccessor<Boolean> DATA_HOLD_POST =
            SynchedEntityData.defineId(GuardEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_CHARGING_CROSSBOW =
            SynchedEntityData.defineId(GuardEntity.class, EntityDataSerializers.BOOLEAN);

    @Nullable
    private BlockPos postPos = null;

    public GuardEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
        if (this.getNavigation() instanceof GroundPathNavigation nav) {
            nav.setCanOpenDoors(true);
            nav.setCanPassDoors(true);
        }
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            this.setDropChance(slot, 0.85F);
        }
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 26.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.34D)
                .add(Attributes.ATTACK_DAMAGE, 3.0D)
                .add(Attributes.FOLLOW_RANGE, 28.0D)
                .add(Attributes.ARMOR, 2.0D);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_HOLD_POST, false);
        this.entityData.define(DATA_CHARGING_CROSSBOW, false);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new OpenDoorGoal(this, true));
        this.goalSelector.addGoal(2, new GuardRangedAttackGoal(this, 1.0D, 22.0F));
        this.goalSelector.addGoal(3, new GuardMeleeAttackGoal(this, 1.08D, false));
        this.goalSelector.addGoal(4, new GuardReturnToPostGoal(this, 0.9D));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.72D) {
            @Override
            public boolean canUse() {
                return !GuardEntity.this.isHoldPost() && super.canUse();
            }
        });
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this, GuardEntity.class, Player.class));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Raider.class, true));
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(
                this,
                Player.class,
                10,
                true,
                false,
                ent -> BastionConfig.GUARDS_HOSTILE_TO_OUTLAWS.get()
                        && ent instanceof ServerPlayer sp
                        && !sp.isCreative()
                        && !sp.isSpectator()
                        && FactionHelper.isRaiderWarlord(sp)
        ));
        this.targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(
                this,
                Mob.class,
                10,
                true,
                false,
                mob -> mob instanceof Enemy && !(mob instanceof Creeper)
        ));
    }

    public boolean isHoldingRangedWeapon() {
        ItemStack main = this.getMainHandItem();
        return main.getItem() instanceof BowItem || main.getItem() instanceof CrossbowItem;
    }

    public boolean isHoldPost() {
        return this.entityData.get(DATA_HOLD_POST);
    }

    public void setHoldPost(boolean holdPost) {
        this.entityData.set(DATA_HOLD_POST, holdPost);
    }

    public boolean isChargingCrossbow() {
        return this.entityData.get(DATA_CHARGING_CROSSBOW);
    }

    public void setChargingCrossbow(boolean charging) {
        this.entityData.set(DATA_CHARGING_CROSSBOW, charging);
    }

    @Nullable
    public BlockPos getPostPos() {
        return this.postPos;
    }

    public void setPostPos(@Nullable BlockPos pos) {
        this.postPos = pos;
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide() && this.postPos == null) {
            this.postPos = this.blockPosition();
        }
        if (!this.level().isClientSide() && this.tickCount % 160 == 0 && this.getTarget() == null && this.getHealth() < this.getMaxHealth()) {
            this.heal(1.0F);
        }
    }

    @Override
    public void performRangedAttack(LivingEntity target, float velocity) {
        ItemStack weapon = this.getMainHandItem();
        boolean isCrossbow = weapon.getItem() instanceof CrossbowItem;

        AbstractArrow arrow = ProjectileUtil.getMobArrow(this, new ItemStack(Items.ARROW), isCrossbow ? 1.0F : velocity);
        if (weapon.getItem() instanceof BowItem bowItem) {
            arrow = bowItem.customArrow(arrow);
        }

        double dx = target.getX() - this.getX();
        double dy = target.getY(0.3333333333333333D) - arrow.getY();
        double dz = target.getZ() - this.getZ();
        double horiz = Math.sqrt(dx * dx + dz * dz);

        int power = EnchantmentHelper.getItemEnchantmentLevel(Enchantments.POWER_ARROWS, weapon);
        int punch = EnchantmentHelper.getItemEnchantmentLevel(Enchantments.PUNCH_ARROWS, weapon);
        int flame = EnchantmentHelper.getItemEnchantmentLevel(Enchantments.FLAMING_ARROWS, weapon);

        double baseDamage = isCrossbow ? 5.0D : 3.5D;
        if (power > 0) {
            baseDamage += power * 0.6D + 0.5D;
        }
        arrow.setBaseDamage(baseDamage);
        if (punch > 0) {
            arrow.setKnockback(punch);
        }
        if (flame > 0) {
            arrow.setSecondsOnFire(100);
        }
        arrow.setCritArrow(isCrossbow);
        arrow.pickup = AbstractArrow.Pickup.DISALLOWED;

        arrow.shoot(dx, dy + horiz * 0.18D, dz, isCrossbow ? 1.8F : 1.6F, 3.0F);
        this.playSound(isCrossbow ? SoundEvents.CROSSBOW_SHOOT : SoundEvents.ARROW_SHOOT, 1.0F, 1.0F / (this.getRandom().nextFloat() * 0.3F + 0.85F));
        this.level().addFreshEntity(arrow);
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer sp && FactionHelper.isRaiderAlly(sp)) {
            sp.displayClientMessage(Component.translatable("msg.bastionbanner.guard.refused"), true);
            this.playSound(SoundEvents.VILLAGER_NO, 0.8F, 1.0F);
            return InteractionResult.SUCCESS;
        }

        ItemStack held = player.getItemInHand(hand);

        if (player.isShiftKeyDown() && held.isEmpty()) {
            if (!this.level().isClientSide()) {
                boolean next = !this.isHoldPost();
                this.setHoldPost(next);
                this.setPostPos(this.blockPosition());
                String key = next ? "msg.bastionbanner.guard.mode_hold" : "msg.bastionbanner.guard.mode_patrol";
                player.displayClientMessage(Component.translatable(key, Math.round(this.getHealth()), Math.round(this.getMaxHealth())), true);
                this.playSound(SoundEvents.VILLAGER_YES, 0.8F, 1.0F);
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide());
        }

        if (held.isEdible() && this.getHealth() < this.getMaxHealth()) {
            if (!this.level().isClientSide()) {
                int nutrition = held.getFoodProperties(this) != null ? held.getFoodProperties(this).getNutrition() : 4;
                this.heal(Math.max(4.0F, nutrition * 1.5F));
                if (!player.getAbilities().instabuild) {
                    held.shrink(1);
                }
                if (this.level() instanceof ServerLevel sl) {
                    sl.sendParticles(ParticleTypes.HEART, this.getX(), this.getY() + 1.8D, this.getZ(), 5, 0.3D, 0.3D, 0.3D, 0.02D);
                }
                this.playSound(SoundEvents.GENERIC_EAT, 0.85F, 1.0F);
                player.displayClientMessage(Component.translatable("msg.bastionbanner.guard.healed", Math.round(this.getHealth()), Math.round(this.getMaxHealth())), true);
                if (player instanceof ServerPlayer sp) {
                    FactionHelper.changeReputation(sp, 2);
                }
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide());
        }

        EquipmentSlot targetSlot = getEquippableSlot(held);
        if (targetSlot != null) {
            if (!this.level().isClientSide()) {
                ItemStack previous = this.getItemBySlot(targetSlot).copy();
                ItemStack toEquip = held.copy();
                toEquip.setCount(1);
                this.setItemSlot(targetSlot, toEquip);
                if (!player.getAbilities().instabuild) {
                    held.shrink(1);
                    if (!previous.isEmpty()) {
                        if (!player.getInventory().add(previous)) {
                            this.spawnAtLocation(previous);
                        }
                    }
                }
                this.playSound(SoundEvents.ARMOR_EQUIP_IRON, 0.9F, 1.0F);
                if (this.level() instanceof ServerLevel sl) {
                    sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.getX(), this.getY() + 1.5D, this.getZ(), 5, 0.3D, 0.3D, 0.3D, 0.02D);
                }
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide());
        }

        return super.mobInteract(player, hand);
    }

    @Nullable
    public static EquipmentSlot getEquippableSlot(ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        if (stack.getItem() instanceof SwordItem
                || stack.getItem() instanceof AxeItem
                || stack.getItem() instanceof BowItem
                || stack.getItem() instanceof CrossbowItem) {
            return EquipmentSlot.MAINHAND;
        }
        if (stack.getItem() instanceof ShieldItem) {
            return EquipmentSlot.OFFHAND;
        }
        if (stack.getItem() instanceof ArmorItem armor) {
            return armor.getEquipmentSlot();
        }
        return null;
    }

    public static boolean isGuardWeapon(ItemStack stack) {
        return stack.getItem() instanceof SwordItem
                || stack.getItem() instanceof AxeItem
                || stack.getItem() instanceof BowItem
                || stack.getItem() instanceof CrossbowItem;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (this.getOffhandItem().getItem() instanceof ShieldItem && !source.isIndirect() && this.getRandom().nextFloat() < 0.35F) {
            this.playSound(SoundEvents.SHIELD_BLOCK, 0.9F, 1.0F);
            return false;
        }
        return super.hurt(source, amount);
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.VILLAGER_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.VILLAGER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.VILLAGER_DEATH;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("HoldPost", this.isHoldPost());
        if (this.postPos != null) {
            tag.putInt("PostX", this.postPos.getX());
            tag.putInt("PostY", this.postPos.getY());
            tag.putInt("PostZ", this.postPos.getZ());
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.setHoldPost(tag.getBoolean("HoldPost"));
        if (tag.contains("PostX")) {
            this.postPos = new BlockPos(tag.getInt("PostX"), tag.getInt("PostY"), tag.getInt("PostZ"));
        }
    }
}
