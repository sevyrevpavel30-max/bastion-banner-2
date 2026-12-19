package com.bastionbanner.world;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;

import javax.annotation.Nullable;

/**
 * Outlaw Black Market trade menu unlocked at Raider Warlord reputation (<= -60).
 * Accessible by right-clicking a Raider Camp Banner or any allied Pillager.
 */
public class BlackMarketMerchant implements Merchant {
    @Nullable
    private Player tradingPlayer;
    private MerchantOffers offers;

    public BlackMarketMerchant() {
        this.offers = buildOffers();
    }

    public static void openFor(ServerPlayer player) {
        BlackMarketMerchant merchant = new BlackMarketMerchant();
        merchant.setTradingPlayer(player);
        merchant.openTradingScreen(player, Component.translatable("gui.bastionbanner.black_market"), 5);
    }

    private static MerchantOffers buildOffers() {
        MerchantOffers list = new MerchantOffers();

        // 1. Sell stolen Village Bell for a big payout
        list.add(new MerchantOffer(
                new ItemStack(Items.BELL, 1),
                new ItemStack(Items.EMERALD, 16),
                6, 0, 0.0F
        ));

        // 2. Sell village bread / rations for emeralds
        list.add(new MerchantOffer(
                new ItemStack(Items.BREAD, 16),
                new ItemStack(Items.EMERALD, 3),
                12, 0, 0.0F
        ));

        // 3. Raider Multishot + Quick Charge Crossbow
        ItemStack crossbow = new ItemStack(Items.CROSSBOW);
        crossbow.enchant(Enchantments.QUICK_CHARGE, 2);
        crossbow.enchant(Enchantments.MULTISHOT, 1);
        list.add(new MerchantOffer(
                new ItemStack(Items.EMERALD, 18),
                new ItemStack(Items.IRON_INGOT, 4),
                crossbow,
                4, 0, 0.0F
        ));

        // 4. Vindicator Marauder Axe
        ItemStack axe = new ItemStack(Items.DIAMOND_AXE);
        axe.enchant(Enchantments.SHARPNESS, 3);
        axe.enchant(Enchantments.UNBREAKING, 2);
        list.add(new MerchantOffer(
                new ItemStack(Items.EMERALD, 24),
                new ItemStack(Items.GOLD_INGOT, 4),
                axe,
                3, 0, 0.0F
        ));

        // 5. Siege TNT pack
        list.add(new MerchantOffer(
                new ItemStack(Items.EMERALD, 10),
                new ItemStack(Items.TNT, 4),
                8, 0, 0.0F
        ));

        // 6. Contraband Saddle + Name Tag
        list.add(new MerchantOffer(
                new ItemStack(Items.EMERALD, 8),
                new ItemStack(Items.SADDLE, 1),
                6, 0, 0.0F
        ));

        // 7. Warlord Goat Horn (if player doesn't have one yet)
        list.add(new MerchantOffer(
                new ItemStack(Items.EMERALD, 12),
                new ItemStack(Items.GOAT_HORN, 1),
                4, 0, 0.0F
        ));

        // 8. Smuggled Totem of Undying (Evoker relic)
        list.add(new MerchantOffer(
                new ItemStack(Items.EMERALD, 48),
                new ItemStack(Items.GOLD_BLOCK, 2),
                new ItemStack(Items.TOTEM_OF_UNDYING, 1),
                2, 0, 0.0F
        ));

        return list;
    }

    @Override
    public void setTradingPlayer(@Nullable Player player) {
        this.tradingPlayer = player;
    }

    @Nullable
    @Override
    public Player getTradingPlayer() {
        return this.tradingPlayer;
    }

    @Override
    public MerchantOffers getOffers() {
        return this.offers;
    }

    @Override
    public void overrideOffers(MerchantOffers offers) {
        this.offers = offers;
    }

    @Override
    public void notifyTrade(MerchantOffer offer) {
        offer.increaseUses();
        if (this.tradingPlayer != null && !this.tradingPlayer.level().isClientSide()) {
            this.tradingPlayer.level().playSound(
                    null,
                    this.tradingPlayer.blockPosition(),
                    SoundEvents.PILLAGER_CELEBRATE,
                    this.tradingPlayer.getSoundSource(),
                    0.8F,
                    1.0F
            );
        }
    }

    @Override
    public void notifyTradeUpdated(ItemStack stack) {
    }

    @Override
    public int getVillagerXp() {
        return 0;
    }

    @Override
    public void overrideXp(int xp) {
    }

    @Override
    public boolean showProgressBar() {
        return false;
    }

    @Override
    public SoundEvent getNotifyTradeSound() {
        return SoundEvents.PILLAGER_AMBIENT;
    }

    @Override
    public boolean isClientSide() {
        return this.tradingPlayer != null && this.tradingPlayer.level().isClientSide();
    }
}
