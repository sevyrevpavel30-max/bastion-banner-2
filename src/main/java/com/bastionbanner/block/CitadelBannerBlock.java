package com.bastionbanner.block;

import com.bastionbanner.data.BastionSavedData;
import com.bastionbanner.entity.GuardEntity;
import com.bastionbanner.world.DirectionUtil;
import com.bastionbanner.world.FactionHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;

public class CitadelBannerBlock extends Block {
    private static final VoxelShape SHAPE = Block.box(2.0D, 0.0D, 2.0D, 14.0D, 16.0D, 14.0D);

    public CitadelBannerBlock(Properties props) {
        super(props);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level instanceof ServerLevel serverLevel && serverLevel.dimension() == Level.OVERWORLD) {
            BastionSavedData data = BastionSavedData.get(serverLevel);
            data.setCitadelPos(pos);
            serverLevel.playSound(null, pos, SoundEvents.BELL_RESONATE, SoundSource.BLOCKS, 1.0F, 1.0F);
            serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5D, pos.getY() + 1.2D, pos.getZ() + 0.5D, 14, 0.5D, 0.4D, 0.5D, 0.02D);
            if (placer instanceof Player player) {
                player.sendSystemMessage(Component.translatable("msg.bastionbanner.citadel.registered", pos.getX(), pos.getY(), pos.getZ()));
            }
        }
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        super.onRemove(state, level, pos, newState, isMoving);
        if (!state.is(newState.getBlock()) && level instanceof ServerLevel serverLevel && serverLevel.dimension() == Level.OVERWORLD) {
            BastionSavedData data = BastionSavedData.get(serverLevel);
            if (pos.equals(data.getCitadelPos())) {
                data.setCitadelPos(null);
                for (Player p : serverLevel.players()) {
                    if (p.blockPosition().distSqr(pos) < 96.0D * 96.0D) {
                        p.sendSystemMessage(Component.translatable("msg.bastionbanner.citadel.removed"));
                    }
                }
            }
        }
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (level instanceof ServerLevel serverLevel && player instanceof ServerPlayer sp && hand == InteractionHand.MAIN_HAND) {
            // Optional garrison fund donation with Emerald (+8 reputation toward Villagers/Citadel)
            ItemStack held = sp.getItemInHand(hand);
            if (held.is(Items.EMERALD)) {
                if (!sp.getAbilities().instabuild) {
                    held.shrink(1);
                }
                FactionHelper.changeReputation(sp, 8);
                serverLevel.playSound(null, pos, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.9F, 1.1F);
                serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5D, pos.getY() + 1.2D, pos.getZ() + 0.5D, 8, 0.35D, 0.3D, 0.35D, 0.02D);
                return InteractionResult.SUCCESS;
            }

            BastionSavedData data = BastionSavedData.get(serverLevel);
            int guardCount = serverLevel.getEntitiesOfClass(GuardEntity.class, new AABB(pos).inflate(64.0D), GuardEntity::isAlive).size();
            int rep = FactionHelper.getReputation(sp);

            sp.sendSystemMessage(Component.translatable("msg.bastionbanner.citadel.status_header"));
            sp.sendSystemMessage(Component.translatable("msg.bastionbanner.citadel.status_rep", rep, FactionHelper.getRankComponent(rep)));
            sp.sendSystemMessage(Component.translatable("msg.bastionbanner.citadel.status_threat", data.getThreat(), guardCount, data.getCamps().size()));

            if (data.isSiegeActive()) {
                sp.sendSystemMessage(Component.translatable(
                        "msg.bastionbanner.citadel.status_siege",
                        data.getSiegeWave(),
                        3,
                        data.getSiegeRaiders().size()
                ));
            }
            if (data.getCamps().isEmpty()) {
                sp.sendSystemMessage(Component.translatable("msg.bastionbanner.citadel.status_no_camps"));
            } else {
                for (BastionSavedData.CampRecord camp : data.getCamps()) {
                    Component dir = DirectionUtil.getDirectionComponent(pos, camp.center());
                    int dist = (int) Math.round(Math.sqrt(pos.distSqr(camp.center())));
                    sp.sendSystemMessage(Component.translatable("msg.bastionbanner.citadel.status_camp", dir, dist, camp.strength()));
                }
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}
