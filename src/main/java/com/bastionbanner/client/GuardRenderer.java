package com.bastionbanner.client;

import com.bastionbanner.BastionBannerMod;
import com.bastionbanner.entity.GuardEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.resources.ResourceLocation;

public class GuardRenderer extends HumanoidMobRenderer<GuardEntity, GuardModel> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(BastionBannerMod.MODID, "textures/entity/guard.png");

    public GuardRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new GuardModel(ctx.bakeLayer(GuardModel.LAYER_LOCATION)), 0.5F);
        this.addLayer(new HumanoidArmorLayer<>(
                this,
                new HumanoidModel<>(ctx.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)),
                new HumanoidModel<>(ctx.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)),
                ctx.getModelManager()
        ));
    }

    @Override
    public ResourceLocation getTextureLocation(GuardEntity entity) {
        return TEXTURE;
    }
}
