package com.bastionbanner.registry;

import com.bastionbanner.BastionBannerMod;
import com.bastionbanner.entity.GuardEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod.EventBusSubscriber(modid = BastionBannerMod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, BastionBannerMod.MODID);

    public static final RegistryObject<EntityType<GuardEntity>> GUARD = ENTITIES.register(
            "guard",
            () -> EntityType.Builder.<GuardEntity>of(GuardEntity::new, MobCategory.CREATURE)
                    .sized(0.6F, 1.95F)
                    .clientTrackingRange(10)
                    .build("guard")
    );

    @SubscribeEvent
    public static void onEntityAttributes(EntityAttributeCreationEvent event) {
        event.put(GUARD.get(), GuardEntity.createAttributes().build());
    }

    private ModEntities() {}
}
