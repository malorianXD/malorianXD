package com.malorianxd.brassdiver.client.model;

import com.malorianxd.brassdiver.BrassDiverMod;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;

/** Box-modelled brass suit with a porthole, backpack tanks and helmet lamp. */
public final class DivingArmorModel {
    public static final ModelLayerLocation INNER_LAYER = layer("diving_armor_inner");
    public static final ModelLayerLocation OUTER_LAYER = layer("diving_armor_outer");
    public static final ModelLayerLocation BOOTS_LAYER = layer("diving_armor_boots");

    private DivingArmorModel() {
    }

    private static ModelLayerLocation layer(String name) {
        return new ModelLayerLocation(new ResourceLocation(BrassDiverMod.MOD_ID, name), "main");
    }

    public static LayerDefinition createInnerLayer() {
        return create(0.35F, false, false);
    }

    public static LayerDefinition createOuterLayer() {
        return create(0.75F, false, true);
    }

    public static LayerDefinition createBootsLayer() {
        return create(0.65F, true, true);
    }

    private static LayerDefinition create(float deformation, boolean boots, boolean details) {
        CubeDeformation dilation = new CubeDeformation(deformation);
        MeshDefinition mesh = HumanoidModel.createMesh(dilation, 0.0F);
        PartDefinition root = mesh.getRoot();
        if (boots) {
            // A short lower-leg cube makes actual boots instead of drawing a
            // second full leggings layer over the inner model.
            root.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(0, 16)
                            .addBox(-2.0F, 8.0F, -2.0F, 4.0F, 4.0F, 4.0F, dilation),
                    PartPose.offset(-1.9F, 12.0F, 0.0F));
            root.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(0, 16).mirror()
                            .addBox(-2.0F, 8.0F, -2.0F, 4.0F, 4.0F, 4.0F, dilation),
                    PartPose.offset(1.9F, 12.0F, 0.0F));
        }
        if (details) {
            // The vanilla hat cube would surround and hide the custom helmet.
            root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, 0.0F));
            addHelmetDetails(root.getChild("head"));
            addChestDetails(root.getChild("body"));
            addArmDetails(root.getChild("right_arm"), false, deformation);
            addArmDetails(root.getChild("left_arm"), true, deformation);
            if (boots) {
                addBootDetails(root.getChild("right_leg"), false, deformation);
                addBootDetails(root.getChild("left_leg"), true, deformation);
            }
        }
        return LayerDefinition.create(mesh, 128, 128);
    }

    private static void addHelmetDetails(PartDefinition head) {
        head.addOrReplaceChild("brass_helmet_shell", CubeListBuilder.create().texOffs(0, 64)
                        .addBox(-5.0F, -9.0F, -5.0F, 10.0F, 10.0F, 10.0F, CubeDeformation.NONE),
                PartPose.offset(0.0F, 0.0F, 0.0F));
        // The dark glass sits just in front of the shell; four brass strips
        // form a readable circular-ish porthole in the box-model style.
        head.addOrReplaceChild("porthole_glass", CubeListBuilder.create().texOffs(40, 64)
                        .addBox(-3.0F, -7.0F, -5.35F, 6.0F, 5.0F, 0.45F, CubeDeformation.NONE),
                PartPose.offset(0.0F, 0.0F, 0.0F));
        head.addOrReplaceChild("porthole_top", CubeListBuilder.create().texOffs(56, 64)
                        .addBox(-4.0F, -8.0F, -5.55F, 8.0F, 1.0F, 0.55F, CubeDeformation.NONE),
                PartPose.offset(0.0F, 0.0F, 0.0F));
        head.addOrReplaceChild("porthole_bottom", CubeListBuilder.create().texOffs(56, 64)
                        .addBox(-4.0F, -2.0F, -5.55F, 8.0F, 1.0F, 0.55F, CubeDeformation.NONE),
                PartPose.offset(0.0F, 0.0F, 0.0F));
        head.addOrReplaceChild("porthole_left", CubeListBuilder.create().texOffs(56, 64)
                        .addBox(-4.0F, -7.0F, -5.55F, 1.0F, 5.0F, 0.55F, CubeDeformation.NONE),
                PartPose.offset(0.0F, 0.0F, 0.0F));
        head.addOrReplaceChild("porthole_right", CubeListBuilder.create().texOffs(56, 64)
                        .addBox(3.0F, -7.0F, -5.55F, 1.0F, 5.0F, 0.55F, CubeDeformation.NONE),
                PartPose.offset(0.0F, 0.0F, 0.0F));
        head.addOrReplaceChild("helmet_lamp", CubeListBuilder.create().texOffs(80, 64)
                        .addBox(-1.5F, -8.0F, -6.2F, 3.0F, 2.0F, 1.0F, CubeDeformation.NONE),
                PartPose.offset(0.0F, 0.0F, 0.0F));
        head.addOrReplaceChild("helmet_valve", CubeListBuilder.create().texOffs(96, 64)
                        .addBox(-1.0F, -10.0F, -1.0F, 2.0F, 1.0F, 2.0F, CubeDeformation.NONE),
                PartPose.offset(0.0F, 0.0F, 0.0F));
    }

    private static void addChestDetails(PartDefinition body) {
        body.addOrReplaceChild("chest_brass_plate", CubeListBuilder.create().texOffs(0, 96)
                        .addBox(-4.5F, 1.0F, -3.25F, 9.0F, 8.0F, 0.65F, CubeDeformation.NONE),
                PartPose.offset(0.0F, 0.0F, 0.0F));
        body.addOrReplaceChild("chest_dark_seal", CubeListBuilder.create().texOffs(24, 96)
                        .addBox(-3.0F, 2.0F, -3.65F, 6.0F, 5.0F, 0.45F, CubeDeformation.NONE),
                PartPose.offset(0.0F, 0.0F, 0.0F));
        body.addOrReplaceChild("tank_harness", CubeListBuilder.create().texOffs(40, 96)
                        .addBox(-4.0F, 1.0F, 2.5F, 8.0F, 10.0F, 2.0F, CubeDeformation.NONE),
                PartPose.offset(0.0F, 0.0F, 0.0F));
        body.addOrReplaceChild("left_tank", CubeListBuilder.create().texOffs(64, 96)
                        .addBox(-3.5F, 0.5F, 4.0F, 3.0F, 11.0F, 2.0F, CubeDeformation.NONE),
                PartPose.offset(0.0F, 0.0F, 0.0F));
        body.addOrReplaceChild("right_tank", CubeListBuilder.create().texOffs(64, 96)
                        .addBox(0.5F, 0.5F, 4.0F, 3.0F, 11.0F, 2.0F, CubeDeformation.NONE),
                PartPose.offset(0.0F, 0.0F, 0.0F));
        body.addOrReplaceChild("tank_hose", CubeListBuilder.create().texOffs(80, 96)
                        .addBox(4.0F, 3.0F, -1.0F, 1.0F, 8.0F, 1.0F, CubeDeformation.NONE),
                PartPose.offset(0.0F, 0.0F, 0.0F));
    }

    private static void addArmDetails(PartDefinition arm, boolean left, float deformation) {
        float x = left ? -1.0F : -3.0F;
        // Detail cubes must extend beyond the dilated base arm, not sit inside it.
        CubeDeformation shoulderGrowth = new CubeDeformation(Math.max(0.0F, deformation - 0.45F));
        CubeDeformation bracerGrowth = new CubeDeformation(deformation + 0.05F);
        arm.addOrReplaceChild(left ? "left_shoulder" : "right_shoulder",
                CubeListBuilder.create().texOffs(88, 80)
                        .addBox(x - 0.5F, -2.5F, -2.5F, 5.0F, 3.0F, 5.0F, shoulderGrowth),
                PartPose.offset(0.0F, 0.0F, 0.0F));
        arm.addOrReplaceChild(left ? "left_bracer" : "right_bracer",
                CubeListBuilder.create().texOffs(88, 96)
                        .addBox(x, 6.0F, -2.5F, 4.0F, 4.0F, 5.0F, bracerGrowth),
                PartPose.offset(0.0F, 0.0F, 0.0F));
    }

    private static void addBootDetails(PartDefinition leg, boolean left, float deformation) {
        CubeDeformation detailGrowth = new CubeDeformation(Math.max(0.0F, deformation - 0.45F));
        leg.addOrReplaceChild(left ? "left_boot_toe" : "right_boot_toe",
                CubeListBuilder.create().texOffs(0, 112)
                        .addBox(-2.5F, 10.0F, -4.0F, 5.0F, 3.0F, 3.0F, detailGrowth),
                PartPose.offset(0.0F, 0.0F, 0.0F));
        leg.addOrReplaceChild(left ? "left_boot_cuff" : "right_boot_cuff",
                CubeListBuilder.create().texOffs(24, 112)
                        .addBox(-2.5F, 7.5F, -2.5F, 5.0F, 2.0F, 5.0F, detailGrowth),
                PartPose.offset(0.0F, 0.0F, 0.0F));
    }
}
