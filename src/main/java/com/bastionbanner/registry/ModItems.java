package com.bastionbanner.registry;

import com.bastionbanner.BastionBannerMod;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModItems {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, BastionBannerMod.MODID);

    public static final RegistryObject<Item> CITADEL_BANNER_ITEM = ITEMS.register(
            "citadel_banner",
            () -> new BlockItem(ModBlocks.CITADEL_BANNER.get(), new Item.Properties())
    );

    public static final RegistryObject<Item> CAMP_BANNER_ITEM = ITEMS.register(
            "camp_banner",
            () -> new BlockItem(ModBlocks.CAMP_BANNER.get(), new Item.Properties())
    );

    private ModItems() {}
}
