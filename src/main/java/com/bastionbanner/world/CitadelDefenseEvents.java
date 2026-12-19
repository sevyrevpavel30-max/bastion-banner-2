package com.bastionbanner.world;

import com.bastionbanner.config.BastionConfig;
import com.bastionbanner.entity.GuardEntity;
import com.bastionbanner.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.List;
import java.util.Optional;

public final class CitadelDefenseEvents {
    private CitadelDefenseEvents() {}

    @SubscribeEvent
    public static void onVillagerInteract(PlayerInteractEvent.EntityInteract event) {
        if (event.getHand() != InteractionHand.MAIN_HAND) {
            return;
        }
        if (!(event.getTarget() instanceof Villager villager)) {
            return;
        }
        if (villager.isBaby() || villager.getVillagerData().getProfession() != VillagerProfession.NONE) {
            return;
        }
        Player player = event.getEntity();
        ItemStack held = player.getMainHandItem();
        if (!GuardEntity.isGuardWeapon(held)) {
            return;
        }

        if (event.getLevel() instanceof ServerLevel level && player instanceof ServerPlayer sp) {
            if (FactionHelper.isRaiderAlly(sp)) {
                sp.displayClientMessage(Component.translatable("msg.bastionbanner.guard.refused"), true);
                level.playSound(null, villager.blockPosition(), SoundEvents.VILLAGER_NO, SoundSource.NEUTRAL, 0.9F, 1.0F);
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.SUCCESS);
                return;
            }

            GuardEntity guard = ModEntities.GUARD.get().create(level);
            if (guard != null) {
                guard.moveTo(villager.getX(), villager.getY(), villager.getZ(), villager.getYRot(), villager.getXRot());
                guard.setPostPos(villager.blockPosition());
                if (villager.hasCustomName()) {
                    guard.setCustomName(villager.getCustomName());
                }
                ItemStack weapon = held.copy();
                weapon.setCount(1);
                guard.setItemSlot(EquipmentSlot.MAINHAND, weapon);
                if (!sp.getAbilities().instabuild) {
                    held.shrink(1);
                }

                level.addFreshEntity(guard);
                villager.discard();

                level.playSound(null, guard.blockPosition(), SoundEvents.ARMOR_EQUIP_IRON, SoundSource.NEUTRAL, 1.0F, 1.0F);
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER, guard.getX(), guard.getY() + 1.4D, guard.getZ(), 12, 0.4D, 0.4D, 0.4D, 0.02D);
                sp.displayClientMessage(Component.translatable("msg.bastionbanner.guard.recruited"), true);
                FactionHelper.changeReputation(sp, 5);
            }
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }

    @SubscribeEvent
    public static void onVillagerTick(LivingEvent.LivingTickEvent event) {
        if (!(event.getEntity() instanceof Villager villager)) {
            return;
        }
        if (!(villager.level() instanceof ServerLevel level)) {
            return;
        }
        if (villager.isBaby() || villager.isSleeping() || !villager.isAlive()) {
            return;
        }
        if ((villager.tickCount + villager.getId()) % 60 != 0) {
            return;
        }
        if (!level.hasNearbyAlivePlayer(villager.getX(), villager.getY(), villager.getZ(), 48.0D)) {
            return;
        }

        VillagerProfession prof = villager.getVillagerData().getProfession();

        if (BastionConfig.ENABLE_BLACKSMITH_GOLEM_REPAIR.get()
                && (prof == VillagerProfession.ARMORER || prof == VillagerProfession.WEAPONSMITH || prof == VillagerProfession.TOOLSMITH)) {
            List<IronGolem> hurtGolems = level.getEntitiesOfClass(
                    IronGolem.class,
                    villager.getBoundingBox().inflate(22.0D),
                    g -> g.isAlive() && g.getHealth() < g.getMaxHealth() - 2.0F
            );
            if (!hurtGolems.isEmpty()) {
                IronGolem golem = hurtGolems.get(0);
                if (villager.distanceToSqr(golem) > 12.25D) {
                    villager.getNavigation().moveTo(golem, 0.65D);
                } else {
                    boolean usedIron = consumeIronNearWorkstation(level, villager);
                    golem.heal(usedIron ? 35.0F : 12.0F);
                    level.playSound(null, golem.blockPosition(), SoundEvents.IRON_GOLEM_REPAIR, SoundSource.NEUTRAL, 0.9F, 1.0F);
                    level.sendParticles(ParticleTypes.HAPPY_VILLAGER, golem.getX(), golem.getY() + 1.6D, golem.getZ(), 8, 0.5D, 0.5D, 0.5D, 0.02D);
                }
            }
        }

        if (BastionConfig.ENABLE_CLERIC_FIELD_HEALING.get() && prof == VillagerProfession.CLERIC) {
            List<GuardEntity> hurtGuards = level.getEntitiesOfClass(
                    GuardEntity.class,
                    villager.getBoundingBox().inflate(16.0D),
                    g -> g.isAlive() && g.getHealth() < g.getMaxHealth() - 1.0F
            );
            if (!hurtGuards.isEmpty()) {
                GuardEntity patient = hurtGuards.get(0);
                patient.heal(6.0F);
                level.playSound(null, patient.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 0.7F, 1.15F);
                level.sendParticles(ParticleTypes.HEART, patient.getX(), patient.getY() + 1.7D, patient.getZ(), 4, 0.3D, 0.3D, 0.3D, 0.02D);
                return;
            }
            // Citadel Champions (>= +50 rep) also get healed by nearby Clerics!
            List<ServerPlayer> hurtChampions = level.getEntitiesOfClass(
                    ServerPlayer.class,
                    villager.getBoundingBox().inflate(14.0D),
                    sp -> sp.isAlive() && sp.getHealth() < sp.getMaxHealth() - 1.0F && FactionHelper.isCitadelChampion(sp)
            );
            if (!hurtChampions.isEmpty()) {
                ServerPlayer champ = hurtChampions.get(0);
                champ.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 0));
                level.playSound(null, champ.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 0.7F, 1.2F);
                level.sendParticles(ParticleTypes.HEART, champ.getX(), champ.getY() + 1.7D, champ.getZ(), 4, 0.3D, 0.3D, 0.3D, 0.02D);
                return;
            }
            List<Villager> hurtVillagers = level.getEntitiesOfClass(
                    Villager.class,
                    villager.getBoundingBox().inflate(14.0D),
                    v -> v.isAlive() && v != villager && v.getHealth() < v.getMaxHealth() - 1.0F
            );
            if (!hurtVillagers.isEmpty()) {
                Villager patient = hurtVillagers.get(0);
                patient.heal(6.0F);
                level.playSound(null, patient.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 0.65F, 1.15F);
                level.sendParticles(ParticleTypes.HEART, patient.getX(), patient.getY() + 1.7D, patient.getZ(), 4, 0.3D, 0.3D, 0.3D, 0.02D);
            }
        }
    }

    private static boolean consumeIronNearWorkstation(ServerLevel level, Villager villager) {
        Optional<GlobalPos> opt = villager.getBrain().getMemory(MemoryModuleType.JOB_SITE);
        if (opt.isEmpty() || !opt.get().dimension().equals(level.dimension())) {
            return false;
        }
        BlockPos site = opt.get().pos();
        for (int dx = -3; dx <= 3; dx++) {
            for (int dy = -2; dy <= 2; dy++) {
                for (int dz = -3; dz <= 3; dz++) {
                    BlockPos pos = site.offset(dx, dy, dz);
                    BlockState state = level.getBlockState(pos);
                    Container c = null;
                    if (state.getBlock() instanceof ChestBlock cb) {
                        c = ChestBlock.getContainer(cb, state, level, pos, true);
                    } else if (state.getBlock() instanceof BarrelBlock) {
                        BlockEntity be = level.getBlockEntity(pos);
                        if (be instanceof Container cont) c = cont;
                    }
                    if (c != null) {
                        for (int i = 0; i < c.getContainerSize(); i++) {
                            ItemStack s = c.getItem(i);
                            if (s.is(Items.IRON_INGOT)) {
                                s.shrink(1);
                                c.setChanged();
                                return true;
                            }
                        }
                    }
                }
            }
        }
        return false;
    }
}
