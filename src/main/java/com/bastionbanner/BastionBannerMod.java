package com.bastionbanner;

import com.bastionbanner.config.BastionConfig;
import com.bastionbanner.registry.ModBlocks;
import com.bastionbanner.registry.ModEntities;
import com.bastionbanner.registry.ModItems;
import com.bastionbanner.world.BastionCommands;
import com.bastionbanner.world.CitadelDefenseEvents;
import com.bastionbanner.world.ExpansionManager;
import com.bastionbanner.world.FactionEvents;
import com.mojang.logging.LogUtils;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

@Mod(BastionBannerMod.MODID)
public class BastionBannerMod {
    public static final String MODID = "bastionbanner";
    public static final Logger LOGGER = LogUtils.getLogger();

    public BastionBannerMod() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();

        ModBlocks.BLOCKS.register(modBus);
        ModItems.ITEMS.register(modBus);
        ModEntities.ENTITIES.register(modBus);

        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, BastionConfig.SPEC);
        modBus.addListener(this::onBuildCreativeTab);

        MinecraftForge.EVENT_BUS.register(CitadelDefenseEvents.class);
        MinecraftForge.EVENT_BUS.register(ExpansionManager.class);
        MinecraftForge.EVENT_BUS.register(FactionEvents.class);
        MinecraftForge.EVENT_BUS.register(BastionCommands.class);
    }

    private void onBuildCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
            event.accept(ModItems.CITADEL_BANNER_ITEM);
            event.accept(ModItems.CAMP_BANNER_ITEM);
        }
    }
}
