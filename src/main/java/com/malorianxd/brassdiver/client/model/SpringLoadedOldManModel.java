package com.malorianxd.brassdiver.client.model;

import com.malorianxd.brassdiver.BrassDiverMod;
import com.malorianxd.brassdiver.entity.SpringLoadedOldManEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;

/** Hand-built thin iron frame, exposed springs, gears, key and three-claw hands. */
public class SpringLoadedOldManModel<T extends SpringLoadedOldManEntity> extends EntityModel<T> {
    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(
            new ResourceLocation(BrassDiverMod.MOD_ID, "spring_loaded_old_man"), "main");
    private static final int IRON_U = 0;
    private static final int IRON_V = 0;
    private static final int DARK_U = 128;
    private static final int DARK_V = 0;
    private static final int COPPER_U = 0;
    private static final int COPPER_V = 128;
    private static final int PATINA_U = 128;
    private static final int PATINA_V = 128;
    private static final int STEEL_U = 0;
    private static final int STEEL_V = 192;
    private static final int GLOW_U = 128;
    private static final int GLOW_V = 192;
    private static final float GROUND_Y = 24.0F;
    private static final float REST_HEIGHT = 104.0F;

    protected final ModelPart root;
    protected final ModelPart body;
    protected final ModelPart head;
    protected final ModelPart key;
    protected final ModelPart leftGear;
    protected final ModelPart rightGear;
    protected final ModelPart leftArm;
    protected final ModelPart rightArm;
    protected final ModelPart leftElbow;
    protected final ModelPart rightElbow;
    protected final ModelPart leftClaw;
    protected final ModelPart rightClaw;
    protected final ModelPart leftLeg;
    protected final ModelPart rightLeg;
    protected final ModelPart leftKnee;
    protected final ModelPart rightKnee;
    protected final ModelPart leftFoot;
    protected final ModelPart rightFoot;
    private final List<ModelPart> springs = new ArrayList<>();

    public SpringLoadedOldManModel(ModelPart root) {
        this.root = root;
        this.body = root.getChild("body");
        this.head = this.body.getChild("head");
        this.key = this.body.getChild("windup_key");
        this.leftGear = this.body.getChild("left_gear");
        this.rightGear = this.body.getChild("right_gear");
        this.leftArm = this.body.getChild("left_arm");
        this.rightArm = this.body.getChild("right_arm");
        this.leftElbow = this.leftArm.getChild("left_elbow");
        this.rightElbow = this.rightArm.getChild("right_elbow");
        this.leftClaw = this.leftElbow.getChild("left_claw");
        this.rightClaw = this.rightElbow.getChild("right_claw");
        this.leftLeg = root.getChild("left_leg");
        this.rightLeg = root.getChild("right_leg");
        this.leftKnee = this.leftLeg.getChild("left_knee");
        this.rightKnee = this.rightLeg.getChild("right_knee");
        this.leftFoot = this.leftKnee.getChild("left_foot");
        this.rightFoot = this.rightKnee.getChild("right_foot");
        collectSprings(root);
    }

    private void collectSprings(ModelPart part) {
        for (String springName : new String[]{"spring", "spine_spring", "neck_spring"}) {
            if (part.hasChild(springName)) {
                this.springs.add(part.getChild(springName));
            }
        }
        for (String name : new String[]{"body", "head", "left_arm", "right_arm", "left_elbow",
                "right_elbow", "left_leg", "right_leg", "left_knee", "right_knee"}) {
            if (part.hasChild(name)) {
                collectSprings(part.getChild(name));
            }
        }
    }

    public static LayerDefinition createBodyLayer() {
        return LayerDefinition.create(createMesh(), 256, 256);
    }

    private static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create()
                        .texOffs(DARK_U, DARK_V).addBox(-7.0F, -44.0F, -3.5F, 14.0F, 40.0F, 7.0F)
                        .texOffs(IRON_U, IRON_V).addBox(-8.0F, -42.0F, -4.0F, 2.0F, 34.0F, 8.0F)
                        .texOffs(IRON_U, IRON_V).addBox(6.0F, -42.0F, -4.0F, 2.0F, 34.0F, 8.0F)
                        .texOffs(COPPER_U, COPPER_V).addBox(-8.0F, -8.0F, -4.5F, 16.0F, 3.0F, 9.0F)
                        .texOffs(PATINA_U, PATINA_V).addBox(-5.0F, -4.0F, -4.0F, 10.0F, 8.0F, 8.0F)
                        .texOffs(STEEL_U, STEEL_V).addBox(-1.0F, -40.0F, -4.2F, 2.0F, 32.0F, 1.0F),
                PartPose.offset(0.0F, -16.0F, 0.0F));

        // Exposed spine and neck coils are geometry, not painted lines.
        addSpring(body, "spine_spring", 0.0F, -43.0F, 4.5F, 35.0F, 2.2F);
        addSpring(body, "neck_spring", 0.0F, -49.0F, 0.0F, 7.0F, 2.0F);
        addHead(body);
        addKey(body);
        addGear(body, "left_gear", -4.5F, -31.0F, -5.0F, 4.0F);
        addGear(body, "right_gear", 4.5F, -22.0F, -5.0F, 3.2F);
        addArm(body, "left_arm", "left_elbow", "left_claw", 10.0F);
        addArm(body, "right_arm", "right_elbow", "right_claw", -10.0F);
        addLeg(root, "left_leg", "left_knee", "left_foot", 5.0F);
        addLeg(root, "right_leg", "right_knee", "right_foot", -5.0F);
        return mesh;
    }

    private static void addHead(PartDefinition body) {
        PartDefinition head = body.addOrReplaceChild("head", CubeListBuilder.create()
                        .texOffs(IRON_U, IRON_V).addBox(-5.0F, -16.0F, -6.0F, 10.0F, 14.0F, 10.0F)
                        .texOffs(DARK_U, DARK_V).addBox(-4.0F, -12.0F, -15.0F, 8.0F, 10.0F, 9.0F)
                        .texOffs(COPPER_U, COPPER_V).addBox(-5.5F, -15.0F, -7.0F, 1.5F, 12.0F, 12.0F)
                        .texOffs(COPPER_U, COPPER_V).addBox(4.0F, -15.0F, -7.0F, 1.5F, 12.0F, 12.0F)
                        .texOffs(PATINA_U, PATINA_V).addBox(-2.5F, -7.0F, -20.0F, 5.0F, 5.0F, 6.0F)
                        .texOffs(DARK_U, DARK_V).addBox(-1.4F, -12.0F, -15.6F, 2.8F, 10.0F, 0.8F)
                        .texOffs(GLOW_U, GLOW_V).addBox(-0.8F, -11.5F, -16.1F, 1.6F, 9.0F, 0.35F)
                        .texOffs(STEEL_U, STEEL_V).addBox(-3.0F, -17.0F, -4.0F, 6.0F, 1.5F, 7.0F),
                PartPose.offset(0.0F, -48.0F, -1.0F));
        // Small mask rivets make the elongated skull readable at distance.
        for (int i = 0; i < 4; i++) {
            head.addOrReplaceChild("rivet_" + i, CubeListBuilder.create()
                            .texOffs(STEEL_U, STEEL_V).addBox(-0.6F, -0.6F, -0.6F, 1.2F, 1.2F, 1.2F),
                    PartPose.offset(i % 2 == 0 ? -4.2F : 4.2F, -13.0F + (i / 2) * 8.0F, -15.8F));
        }
    }

    private static void addKey(PartDefinition body) {
        PartDefinition key = body.addOrReplaceChild("windup_key", CubeListBuilder.create()
                        .texOffs(STEEL_U, STEEL_V).addBox(-2.0F, -2.0F, -8.0F, 4.0F, 4.0F, 9.0F)
                        .texOffs(COPPER_U, COPPER_V).addBox(-3.0F, -3.0F, 0.0F, 6.0F, 6.0F, 2.0F)
                        .texOffs(COPPER_U, COPPER_V).addBox(-1.5F, -15.0F, 0.0F, 3.0F, 13.0F, 2.0F)
                        .texOffs(PATINA_U, PATINA_V).addBox(-10.0F, -18.0F, 0.0F, 8.0F, 5.0F, 2.0F)
                        .texOffs(PATINA_U, PATINA_V).addBox(2.0F, -18.0F, 0.0F, 8.0F, 5.0F, 2.0F)
                        .texOffs(IRON_U, IRON_V).addBox(-11.0F, -19.0F, 0.2F, 2.0F, 7.0F, 1.6F)
                        .texOffs(IRON_U, IRON_V).addBox(9.0F, -19.0F, 0.2F, 2.0F, 7.0F, 1.6F),
                PartPose.offset(0.0F, -28.0F, 7.0F));
        for (int i = 0; i < 8; i++) {
            double angle = i * Math.PI * 2.0D / 8.0D;
            key.addOrReplaceChild("ratchet_" + i, CubeListBuilder.create()
                            .texOffs(STEEL_U, STEEL_V).addBox(-1.0F, -1.0F, -0.5F, 2.0F, 4.0F, 1.0F),
                    PartPose.offsetAndRotation((float) Math.cos(angle) * 5.0F,
                            (float) Math.sin(angle) * 5.0F, 1.0F,
                            0.0F, 0.0F, (float) angle));
        }
    }

    private static void addGear(PartDefinition body, String name, float x, float y, float z, float radius) {
        PartDefinition gear = body.addOrReplaceChild(name, CubeListBuilder.create()
                        .texOffs(COPPER_U, COPPER_V).addBox(-radius, -radius, -1.0F,
                                radius * 2.0F, radius * 2.0F, 2.0F)
                        .texOffs(DARK_U, DARK_V).addBox(-radius * 0.35F, -radius * 0.35F, -1.4F,
                                radius * 0.7F, radius * 0.7F, 2.8F),
                PartPose.offset(x, y, z));
        for (int i = 0; i < 8; i++) {
            double angle = i * Math.PI * 2.0D / 8.0D;
            gear.addOrReplaceChild("tooth_" + i, CubeListBuilder.create()
                            .texOffs(STEEL_U, STEEL_V).addBox(-0.8F, -1.5F, -0.8F, 1.6F, 3.0F, 1.6F),
                    PartPose.offsetAndRotation((float) Math.cos(angle) * radius,
                            (float) Math.sin(angle) * radius, 0.0F,
                            0.0F, 0.0F, (float) angle));
        }
    }

    private static void addArm(PartDefinition body, String armName, String elbowName,
                               String clawName, float x) {
        PartDefinition arm = body.addOrReplaceChild(armName, CubeListBuilder.create()
                        .texOffs(DARK_U, DARK_V).addBox(-2.0F, 0.0F, -2.0F, 4.0F, 25.0F, 4.0F)
                        .texOffs(COPPER_U, COPPER_V).addBox(-2.5F, 2.0F, -2.5F, 5.0F, 2.0F, 5.0F)
                        .texOffs(PATINA_U, PATINA_V).addBox(-2.3F, 20.0F, -2.3F, 4.6F, 2.0F, 4.6F),
                PartPose.offset(x, -41.0F, 0.0F));
        addSpring(arm, 0.0F, 20.0F, 0.0F, 8.0F, 2.4F);
        PartDefinition elbow = arm.addOrReplaceChild(elbowName, CubeListBuilder.create()
                        .texOffs(IRON_U, IRON_V).addBox(-1.7F, 0.0F, -1.7F, 3.4F, 24.0F, 3.4F)
                        .texOffs(COPPER_U, COPPER_V).addBox(-2.2F, 2.0F, -2.2F, 4.4F, 2.0F, 4.4F),
                PartPose.offset(0.0F, 25.0F, 0.0F));
        addSpring(elbow, 0.0F, 0.0F, 0.0F, 8.0F, 2.2F);
        addClaw(elbow, clawName);
    }

    private static void addClaw(PartDefinition elbow, String name) {
        PartDefinition claw = elbow.addOrReplaceChild(name, CubeListBuilder.create()
                        .texOffs(DARK_U, DARK_V).addBox(-3.5F, 0.0F, -2.0F, 7.0F, 4.0F, 4.0F)
                        .texOffs(COPPER_U, COPPER_V).addBox(-4.0F, 1.0F, -2.5F, 8.0F, 1.5F, 5.0F),
                PartPose.offset(0.0F, 24.0F, 0.0F));
        for (int i = -1; i <= 1; i++) {
            claw.addOrReplaceChild("finger_" + (i + 1), CubeListBuilder.create()
                            .texOffs(STEEL_U, STEEL_V).addBox(-0.65F, 0.0F, -0.7F, 1.3F, 7.0F, 1.4F)
                            .texOffs(IRON_U, IRON_V).addBox(-0.45F, 6.0F, -1.8F, 0.9F, 5.0F, 1.2F)
                            .texOffs(STEEL_U, STEEL_V).addBox(-0.2F, 10.0F, -2.8F, 0.4F, 2.5F, 1.0F),
                    PartPose.offsetAndRotation(i * 2.4F, 3.0F, 0.0F,
                            -0.22F, 0.0F, i * 0.16F));
        }
    }

    private static void addLeg(PartDefinition root, String legName, String kneeName,
                               String footName, float x) {
        PartDefinition leg = root.addOrReplaceChild(legName, CubeListBuilder.create()
                        .texOffs(DARK_U, DARK_V).addBox(-2.2F, 0.0F, -2.2F, 4.4F, 20.0F, 4.4F)
                        .texOffs(COPPER_U, COPPER_V).addBox(-2.7F, 2.0F, -2.7F, 5.4F, 2.0F, 5.4F)
                        .texOffs(PATINA_U, PATINA_V).addBox(-2.5F, 16.0F, -2.5F, 5.0F, 2.0F, 5.0F),
                PartPose.offset(x, -16.0F, 0.0F));
        addSpring(leg, 0.0F, 15.0F, 0.0F, 8.0F, 2.5F);
        PartDefinition knee = leg.addOrReplaceChild(kneeName, CubeListBuilder.create()
                        .texOffs(IRON_U, IRON_V).addBox(-1.8F, 0.0F, -1.8F, 3.6F, 16.0F, 3.6F)
                        .texOffs(COPPER_U, COPPER_V).addBox(-2.3F, 2.0F, -2.3F, 4.6F, 2.0F, 4.6F),
                PartPose.offset(0.0F, 20.0F, 0.0F));
        addSpring(knee, 0.0F, 0.0F, 0.0F, 7.0F, 2.2F);
        knee.addOrReplaceChild(footName, CubeListBuilder.create()
                        .texOffs(DARK_U, DARK_V).addBox(-3.0F, 0.0F, -5.0F, 6.0F, 3.0F, 10.0F)
                        .texOffs(STEEL_U, STEEL_V).addBox(-3.2F, 3.0F, -5.5F, 6.4F, 1.0F, 11.0F)
                        .texOffs(COPPER_U, COPPER_V).addBox(-2.5F, 1.0F, -6.0F, 5.0F, 1.5F, 2.0F),
                PartPose.offset(0.0F, 16.0F, 0.0F));
    }

    private static void addSpring(PartDefinition parent, float x, float y, float z,
                                  float length, float radius) {
        addSpring(parent, "spring", x, y, z, length, radius);
    }

    private static void addSpring(PartDefinition parent, String name, float x, float y, float z,
                                  float length, float radius) {
        CubeListBuilder builder = CubeListBuilder.create();
        int coils = Math.max(4, (int) (length / 2.0F));
        for (int i = 0; i < coils; i++) {
            float yy = i * length / coils;
            float offset = (i % 2 == 0 ? 0.35F : -0.35F);
            builder.texOffs(STEEL_U, STEEL_V)
                    .addBox(-radius + offset, yy, -radius, radius * 2.0F, 0.65F, 0.65F)
                    .addBox(-radius + offset, yy, radius - 0.65F, radius * 2.0F, 0.65F, 0.65F)
                    .addBox(-radius, yy, -radius + offset, 0.65F, 0.65F, radius * 2.0F)
                    .addBox(radius - 0.65F, yy, -radius + offset, 0.65F, 0.65F, radius * 2.0F);
        }
        parent.addOrReplaceChild(name, builder, PartPose.offset(x, y, z));
    }

    @Override
    public void setupAnim(T entity, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float netHeadYaw, float headPitch) {
        resetPose();
        float partialTick = Mth.clamp(ageInTicks - entity.tickCount, 0.0F, 1.0F);
        float fold = entity.getFold(partialTick);
        float crouch = entity.getCrouch(partialTick);
        float height = Mth.lerp(fold, SpringLoadedOldManEntity.STANDING_HEIGHT,
                SpringLoadedOldManEntity.FOLDED_HEIGHT);
        height = Mth.lerp(crouch, height, Math.min(height, SpringLoadedOldManEntity.WINDUP_HEIGHT));
        float verticalScale = height / SpringLoadedOldManEntity.STANDING_HEIGHT;
        this.root.yScale = verticalScale;
        this.root.y = GROUND_Y * (1.0F - verticalScale);

        SpringLoadedOldManEntity.State state = entity.getState();
        String animation = entity.getAnimationName();
        boolean statue = state == SpringLoadedOldManEntity.State.OBSERVE
                || state == SpringLoadedOldManEntity.State.RELEASING
                || state == SpringLoadedOldManEntity.State.WINDUP
                || state == SpringLoadedOldManEntity.State.STUNNED
                || state == SpringLoadedOldManEntity.State.WAITING;
        float walk = statue ? 0.0F : entity.getWalkAmount(partialTick);
        float phase = entity.getWalkPhase(partialTick);
        float stride = Mth.cos(phase) * walk;
        float sprint = animation.equals("sprint_tall") || animation.equals("dash_strike") ? 1.0F : 0.0F;
        float crawl = animation.equals("crawl_folded") ? 1.0F : 0.0F;

        this.body.y = -16.0F + 8.0F * fold + 10.0F * crouch;
        this.body.xRot = 0.16F + 0.82F * fold + 0.30F * crouch + 0.10F * sprint;
        this.body.zRot = stride * 0.035F * (1.0F - fold);
        this.head.yRot = netHeadYaw * ((float) Math.PI / 180.0F) * 0.65F;
        this.head.xRot = -this.body.xRot * 0.72F + headPitch * ((float) Math.PI / 180.0F) * 0.45F;

        this.leftLeg.xRot = stride * (0.48F + sprint * 0.25F) - 0.72F * fold - 0.42F * crouch;
        this.rightLeg.xRot = -stride * (0.48F + sprint * 0.25F) - 0.72F * fold - 0.42F * crouch;
        this.leftKnee.xRot = Math.max(0.0F, -stride) * 0.55F + 1.18F * fold + 0.82F * crouch;
        this.rightKnee.xRot = Math.max(0.0F, stride) * 0.55F + 1.18F * fold + 0.82F * crouch;
        this.leftFoot.xRot = -(this.leftLeg.xRot + this.leftKnee.xRot);
        this.rightFoot.xRot = -(this.rightLeg.xRot + this.rightKnee.xRot);

        this.leftArm.xRot = -stride * 0.38F - 0.30F * fold - 0.55F * crouch;
        this.rightArm.xRot = stride * 0.38F - 0.30F * fold - 0.55F * crouch;
        this.leftArm.zRot = -0.10F - 0.22F * fold;
        this.rightArm.zRot = 0.10F + 0.22F * fold;
        this.leftElbow.xRot = -0.18F - 0.65F * fold - 0.45F * crouch;
        this.rightElbow.xRot = -0.18F - 0.65F * fold - 0.45F * crouch;
        this.leftClaw.xRot = 0.15F + crawl * 0.35F;
        this.rightClaw.xRot = 0.15F + crawl * 0.35F;

        if (state == SpringLoadedOldManEntity.State.DASH || state == SpringLoadedOldManEntity.State.LEAP) {
            this.body.xRot += 0.38F;
            this.leftArm.xRot = -1.42F;
            this.rightArm.xRot = -1.42F;
            this.leftElbow.xRot = -0.12F;
            this.rightElbow.xRot = -0.12F;
            this.leftClaw.xRot = -0.65F;
            this.rightClaw.xRot = -0.65F;
        } else if (state == SpringLoadedOldManEntity.State.STUNNED) {
            float progress = entity.getStateProgress(partialTick);
            this.root.x = Mth.sin(ageInTicks * 2.4F) * 0.8F * (1.0F - progress);
            this.body.zRot += Mth.sin(ageInTicks * 1.9F) * 0.12F * (1.0F - progress);
            this.head.xRot += 0.45F;
            this.leftArm.zRot -= 0.35F;
            this.rightArm.zRot += 0.35F;
        }

        float keySpeed = state == SpringLoadedOldManEntity.State.WINDUP
                || state == SpringLoadedOldManEntity.State.DASH
                || state == SpringLoadedOldManEntity.State.RELEASING ? 0.52F : 0.025F;
        this.key.zRot = ageInTicks * keySpeed;
        this.leftGear.zRot = ageInTicks * 0.08F;
        this.rightGear.zRot = -ageInTicks * 0.11F;
        float compression = 1.0F - 0.48F * crouch - 0.20F * fold;
        for (ModelPart spring : this.springs) {
            spring.yScale = compression;
        }
    }

    private void resetPose() {
        this.root.x = 0.0F;
        this.root.y = 0.0F;
        this.root.z = 0.0F;
        this.root.xRot = 0.0F;
        this.root.yRot = 0.0F;
        this.root.zRot = 0.0F;
        this.root.xScale = 1.0F;
        this.root.yScale = 1.0F;
        this.root.zScale = 1.0F;
        this.body.x = 0.0F;
        this.body.y = -16.0F;
        this.body.z = 0.0F;
        this.body.xRot = 0.0F;
        this.body.yRot = 0.0F;
        this.body.zRot = 0.0F;
        this.head.xRot = 0.0F;
        this.head.yRot = 0.0F;
        this.head.zRot = 0.0F;
        this.key.xRot = 0.0F;
        this.key.yRot = 0.0F;
        this.key.zRot = 0.0F;
        this.leftGear.zRot = 0.0F;
        this.rightGear.zRot = 0.0F;
        resetLimb(this.leftArm);
        resetLimb(this.rightArm);
        resetLimb(this.leftElbow);
        resetLimb(this.rightElbow);
        resetLimb(this.leftClaw);
        resetLimb(this.rightClaw);
        resetLimb(this.leftLeg);
        resetLimb(this.rightLeg);
        resetLimb(this.leftKnee);
        resetLimb(this.rightKnee);
        resetLimb(this.leftFoot);
        resetLimb(this.rightFoot);
        for (ModelPart spring : this.springs) {
            spring.yScale = 1.0F;
        }
    }

    private static void resetLimb(ModelPart part) {
        part.xRot = 0.0F;
        part.yRot = 0.0F;
        part.zRot = 0.0F;
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight,
                               int packedOverlay, float red, float green, float blue, float alpha) {
        this.root.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
    }
}
