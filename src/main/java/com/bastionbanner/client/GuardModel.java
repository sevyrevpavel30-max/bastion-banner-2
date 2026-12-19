package com.bastionbanner.client;

import com.bastionbanner.BastionBannerMod;
import com.bastionbanner.entity.GuardEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;

public class GuardModel extends HumanoidModel<GuardEntity> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(BastionBannerMod.MODID, "guard"), "main");

    public GuardModel(ModelPart root) {
        super(root);
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0.0F);
        // Attach iconic villager nose directly onto the humanoid head
        mesh.getRoot().getChild("head").addOrReplaceChild(
                "nose",
                CubeListBuilder.create().texOffs(24, 0).addBox(-1.0F, -3.0F, -6.0F, 2.0F, 4.0F, 2.0F),
                PartPose.ZERO
        );
        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void prepareMobModel(GuardEntity entity, float limbSwing, float limbSwingAmount, float partialTick) {
        this.rightArmPose = ArmPose.EMPTY;
        this.leftArmPose = ArmPose.EMPTY;

        ItemStack main = entity.getMainHandItem();
        ItemStack off = entity.getOffhandItem();

        ArmPose mainPose = ArmPose.EMPTY;
        if (!main.isEmpty()) {
            mainPose = ArmPose.ITEM;
            if (main.getItem() instanceof BowItem && entity.isUsingItem()) {
                mainPose = ArmPose.BOW_AND_ARROW;
            } else if (main.getItem() instanceof CrossbowItem) {
                mainPose = entity.isChargingCrossbow() ? ArmPose.CROSSBOW_CHARGE : ArmPose.CROSSBOW_HOLD;
            }
        }

        ArmPose offPose = ArmPose.EMPTY;
        if (!off.isEmpty()) {
            offPose = (off.getItem() instanceof ShieldItem && entity.isAggressive()) ? ArmPose.BLOCK : ArmPose.ITEM;
        }

        if (entity.getMainArm() == HumanoidArm.RIGHT) {
            this.rightArmPose = mainPose;
            this.leftArmPose = offPose;
        } else {
            this.leftArmPose = mainPose;
            this.rightArmPose = offPose;
        }

        super.prepareMobModel(entity, limbSwing, limbSwingAmount, partialTick);
    }
}
