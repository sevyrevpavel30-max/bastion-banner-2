package com.bastionbanner.block;

import com.bastionbanner.data.BastionSavedData;
import com.bastionbanner.world.BlackMarketMerchant;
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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class CampBannerBlock extends Block {
    private static final VoxelShape SHAPE = Block.box(2.0D, 0.0D, 2.0D, 14.0D, 16.0D, 14.0D);

    public CampBannerBlock(Properties props) {
        super(props);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel serverLevel && player instanceof ServerPlayer sp) {
            ItemStack held = player.getItemInHand(hand);

            // 1. Offering tribute (Emerald / Gold Ingot / Stolen Bell) aligns player toward Raiders
            int tributeDelta = 0;
            if (held.is(Items.EMERALD)) tributeDelta = -10;
            else if (held.is(Items.GOLD_INGOT)) tributeDelta = -8;
            else if (held.is(Items.BELL)) tributeDelta = -25;

            if (tributeDelta != 0) {
                if (!sp.getAbilities().instabuild) {
                    held.shrink(1);
                }
                FactionHelper.changeReputation(sp, tributeDelta);
                serverLevel.playSound(null, pos, SoundEvents.PILLAGER_AMBIENT, SoundSource.BLOCKS, 0.9F, 0.95F);
                serverLevel.sendParticles(ParticleTypes.WITCH, pos.getX() + 0.5D, pos.getY() + 1.1D, pos.getZ() + 0.5D, 10, 0.4D, 0.3D, 0.4D, 0.02D);
                return InteractionResult.SUCCESS;
            }

            // 2. Raider Warlord (<= -60): open Raider Black Market!
            if (FactionHelper.isRaiderWarlord(sp)) {
                BlackMarketMerchant.openFor(sp);
                return InteractionResult.SUCCESS;
            }

            // 3. Otherwise show faction hint
            int rep = FactionHelper.getReputation(sp);
            sp.sendSystemMessage(Component.translatable("msg.bastionbanner.camp.banner_hint", rep, FactionHelper.getRankComponent(rep)));
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        super.onRemove(state, level, pos, newState, isMoving);
        if (!state.is(newState.getBlock()) && level instanceof ServerLevel serverLevel && serverLevel.dimension() == Level.OVERWORLD) {
            BastionSavedData data = BastionSavedData.get(serverLevel);
            if (data.removeCampByBanner(pos)) {
                int drop = 35;
                data.addThreat(-drop);
                serverLevel.playSound(null, pos, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.BLOCKS, 1.0F, 1.0F);
                serverLevel.sendParticles(ParticleTypes.EXPLOSION, pos.getX() + 0.5D, pos.getY() + 0.7D, pos.getZ() + 0.5D, 3, 0.4D, 0.4D, 0.4D, 0.05D);
                serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5D, pos.getY() + 1.0D, pos.getZ() + 0.5D, 16, 0.8D, 0.6D, 0.8D, 0.03D);
                for (Player p : serverLevel.players()) {
                    if (p.blockPosition().distSqr(pos) < 180.0D * 180.0D) {
                        p.sendSystemMessage(Component.translatable("msg.bastionbanner.camp.destroyed", drop));
                    }
                }
            }
        }
    }
}
