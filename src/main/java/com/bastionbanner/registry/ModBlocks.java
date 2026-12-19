package com.bastionbanner.registry;

import com.bastionbanner.BastionBannerMod;
import com.bastionbanner.block.CampBannerBlock;
import com.bastionbanner.block.CitadelBannerBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModBlocks {
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, BastionBannerMod.MODID);

    public static final RegistryObject<Block> CITADEL_BANNER = BLOCKS.register(
            "citadel_banner",
            () -> new CitadelBannerBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLUE)
                    .strength(3.0F, 8.0F)
                    .sound(SoundType.METAL)
                    .noOcclusion())
    );

    public static final RegistryObject<Block> CAMP_BANNER = BLOCKS.register(
            "camp_banner",
            () -> new CampBannerBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_RED)
                    .strength(1.5F, 3.0F)
                    .sound(SoundType.WOOD)
                    .noOcclusion())
    );

    private ModBlocks() {}
}
