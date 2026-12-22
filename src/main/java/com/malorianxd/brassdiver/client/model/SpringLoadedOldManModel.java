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

/**
 * Reference-matched, hand-built voxel mechanism: an open iron frame, exposed
 * coils, a long masked head, a figure-eight wind-up key and three-joint claws.
 * All dimensions are in vanilla model units (16 units per block).
 */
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
    private static final float HIP_Y = -22.0F;
    private static final float DEG_TO_RAD = (float) Math.PI / 180.0F;

    protected final ModelPart root;
    protected final ModelPart body;
    protected final ModelPart head;
    protected final ModelPart key;
    protected final ModelPart leftGear;
    protected final ModelPart rightGear;
    protected final ModelPart backGear;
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
    private final List<ModelPart> fingerBases = new ArrayList<>();
    private final List<ModelPart> fingerMiddles = new ArrayList<>();
    private final List<ModelPart> fingerTips = new ArrayList<>();

    public SpringLoadedOldManModel(ModelPart root) {
        this.root = root;
        this.body = root.getChild("body");
        this.head = this.body.getChild("head");
        this.key = this.body.getChild("windup_key");
        this.leftGear = this.body.getChild("left_gear");
        this.rightGear = this.body.getChild("right_gear");
        this.backGear = this.body.getChild("back_gear");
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
        collectFingers(this.leftClaw);
        collectFingers(this.rightClaw);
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

    private void collectFingers(ModelPart claw) {
        for (int i = 0; i < 3; i++) {
            ModelPart base = claw.getChild("finger_" + i);
            ModelPart middle = base.getChild("middle");
            this.fingerBases.add(base);
            this.fingerMiddles.add(middle);
            this.fingerTips.add(middle.getChild("tip"));
        }
    }

    public static LayerDefinition createBodyLayer() {
        return LayerDefinition.create(createMesh(), 256, 256);
    }

    private static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        // The torso is deliberately an open ladder/frame, not a solid box.
        CubeListBuilder bodyBuilder = CubeListBuilder.create()
                .texOffs(DARK_U, DARK_V).addBox(-1.3F, -37.0F, -1.5F, 2.6F, 32.0F, 3.0F)
                .texOffs(IRON_U, IRON_V).addBox(-6.2F, -35.0F, -2.0F, 1.6F, 27.0F, 4.0F)
                .texOffs(IRON_U, IRON_V).addBox(4.6F, -35.0F, -2.0F, 1.6F, 27.0F, 4.0F)
                .texOffs(COPPER_U, COPPER_V).addBox(-7.2F, -37.0F, -3.2F, 14.4F, 2.4F, 6.4F)
                .texOffs(COPPER_U, COPPER_V).addBox(-5.8F, -8.0F, -3.0F, 11.6F, 3.0F, 6.0F)
                .texOffs(DARK_U, DARK_V).addBox(-3.8F, -5.0F, -2.2F, 7.6F, 4.0F, 4.4F)
                .texOffs(STEEL_U, STEEL_V).addBox(-0.8F, -33.0F, -4.1F, 1.6F, 22.0F, 1.2F);
        for (int i = 0; i < 5; i++) {
            // Keep the upper rung fixed and compress the lower four into the
            // shorter torso instead of moving the whole chest with the hips.
            float y = -31.0F + i * 4.5F;
            bodyBuilder.texOffs(IRON_U, IRON_V)
                    .addBox(-5.8F, y, -3.8F, 11.6F, 1.25F, 1.4F)
                    .addBox(-5.8F, y, 2.5F, 11.6F, 1.25F, 1.4F)
                    .texOffs(COPPER_U, COPPER_V)
                    .addBox(-6.3F, y - 0.35F, -4.1F, 1.4F, 2.0F, 1.8F)
                    .addBox(4.9F, y - 0.35F, -4.1F, 1.4F, 2.0F, 1.8F);
        }
        bodyBuilder.texOffs(PATINA_U, PATINA_V)
                .addBox(-4.8F, -12.0F, -3.7F, 2.0F, 5.0F, 1.4F)
                .addBox(2.8F, -12.0F, -3.7F, 2.0F, 5.0F, 1.4F);
        PartDefinition body = root.addOrReplaceChild("body", bodyBuilder, PartPose.offset(0.0F, HIP_Y, 0.0F));

        addSpring(body, "spine_spring", 0.0F, -34.0F, 3.8F, 25.0F, 1.7F);
        addSpring(body, "neck_spring", 0.0F, -43.0F, 1.5F, 7.0F, 1.5F);
        addJoint(body, "left_shoulder", -7.5F, -34.0F, 0.0F, 4.0F);
        addJoint(body, "right_shoulder", 7.5F, -34.0F, 0.0F, 4.0F);
        addHead(body);
        addKey(body);
        addGear(body, "left_gear", 0.0F, -23.0F, -5.0F, 5.0F, 10);
        addGear(body, "right_gear", 0.0F, -7.0F, -4.8F, 3.2F, 8);
        addGear(body, "back_gear", 0.0F, -22.0F, 5.0F, 6.0F, 12);
        addArm(body, "left_arm", "left_elbow", "left_claw", 9.0F);
        addArm(body, "right_arm", "right_elbow", "right_claw", -9.0F);
        addLeg(root, "left_leg", "left_knee", "left_foot", 4.5F);
        addLeg(root, "right_leg", "right_knee", "right_foot", -4.5F);
        return mesh;
    }

    /** Long layered mask with a recessed, narrow vertical orange visor. */
    private static void addHead(PartDefinition body) {
        PartDefinition head = body.addOrReplaceChild("head", CubeListBuilder.create()
                        .texOffs(DARK_U, DARK_V).addBox(-4.2F, -14.0F, -4.5F, 8.4F, 12.0F, 9.0F)
                        .texOffs(IRON_U, IRON_V).addBox(-5.2F, -15.0F, -5.5F, 10.4F, 3.0F, 11.0F)
                        .texOffs(IRON_U, IRON_V).addBox(-5.0F, -4.0F, -5.5F, 10.0F, 2.5F, 11.0F)
                        .texOffs(COPPER_U, COPPER_V).addBox(-5.8F, -12.0F, -5.8F, 1.4F, 9.0F, 11.0F)
                        .texOffs(COPPER_U, COPPER_V).addBox(4.4F, -12.0F, -5.8F, 1.4F, 9.0F, 11.0F)
                        .texOffs(PATINA_U, PATINA_V).addBox(-4.5F, -13.0F, 3.8F, 9.0F, 8.0F, 1.5F)
                        .texOffs(IRON_U, IRON_V).addBox(-4.2F, -12.0F, -10.0F, 8.4F, 9.0F, 5.5F)
                        .texOffs(DARK_U, DARK_V).addBox(-3.0F, -11.0F, -10.8F, 3.4F, 8.5F, 0.8F)
                        .texOffs(GLOW_U, GLOW_V).addBox(-1.9F, -10.5F, -11.3F, 1.25F, 7.5F, 0.35F)
                        .texOffs(GLOW_U, GLOW_V).addBox(-1.55F, -9.5F, -11.55F, 0.45F, 5.5F, 0.2F)
                        .texOffs(COPPER_U, COPPER_V).addBox(-3.4F, -11.5F, -11.0F, 0.65F, 9.0F, 0.8F)
                        .texOffs(COPPER_U, COPPER_V).addBox(0.4F, -11.5F, -11.0F, 0.65F, 9.0F, 0.8F)
                        .texOffs(STEEL_U, STEEL_V).addBox(-4.8F, -3.0F, -9.5F, 9.6F, 1.5F, 4.0F)
                        .texOffs(PATINA_U, PATINA_V).addBox(-3.5F, -1.8F, -8.5F, 7.0F, 1.5F, 3.0F),
                PartPose.offset(0.0F, -42.0F, -1.0F));
        for (int i = 0; i < 6; i++) {
            float x = i % 2 == 0 ? -5.0F : 4.4F;
            float y = -12.0F + (i / 2) * 3.5F;
            head.addOrReplaceChild("rivet_" + i, CubeListBuilder.create()
                            .texOffs(STEEL_U, STEEL_V).addBox(-0.55F, -0.55F, -0.55F, 1.1F, 1.1F, 1.1F),
                    PartPose.offset(x, y, -6.0F));
        }
        // Separate brow plates keep the head readable as stacked iron, not a cube.
        for (int i = 0; i < 3; i++) {
            head.addOrReplaceChild("brow_" + i, CubeListBuilder.create()
                            .texOffs(i == 1 ? PATINA_U : IRON_U, i == 1 ? PATINA_V : IRON_V)
                            .addBox(-4.5F, -0.6F, -1.0F, 9.0F, 1.2F, 2.0F),
                    PartPose.offset(0.0F, -15.5F + i * 1.5F, -5.5F - i * 0.6F));
        }
    }

    /** A flat, open figure-eight handle on a short shaft coaxial with the back gear. */
    private static void addKey(PartDefinition body) {
        PartDefinition key = body.addOrReplaceChild("windup_key", CubeListBuilder.create()
                        .texOffs(COPPER_U, COPPER_V).addBox(-1.1F, -1.1F, -0.5F, 2.2F, 2.2F, 6.5F)
                        .texOffs(STEEL_U, STEEL_V).addBox(-1.8F, -1.8F, 3.5F, 3.6F, 3.6F, 1.4F)
                        .texOffs(COPPER_U, COPPER_V).addBox(-1.4F, -1.4F, 5.0F, 2.8F, 2.8F, 2.4F),
                PartPose.offset(0.0F, -22.0F, 5.0F));
        addLoop(key, "lower_loop", 0.0F, -6.0F, 6.5F, 5.0F, 8, 1.8F, 2.2F);
        addLoop(key, "upper_loop", 0.0F, -16.0F, 6.5F, 5.0F, 8, 1.8F, 2.2F);
        key.addOrReplaceChild("loop_bridge", CubeListBuilder.create()
                        .texOffs(COPPER_U, COPPER_V).addBox(-1.2F, -1.4F, -1.1F, 2.4F, 2.8F, 2.2F),
                PartPose.offset(0.0F, -11.0F, 6.5F));
    }

    /** Open polygonal rim; the empty center is intentional. */
    private static void addLoop(PartDefinition parent, String name, float centerX, float centerY,
                                float centerZ, float radius, int segments, float thickness, float depth) {
        float segmentLength = (float) (2.0D * radius * Math.tan(Math.PI / segments)) + thickness * 0.35F;
        for (int i = 0; i < segments; i++) {
            double angle = i * Math.PI * 2.0D / segments;
            float x = centerX + (float) Math.cos(angle) * radius;
            float y = centerY + (float) Math.sin(angle) * radius;
            parent.addOrReplaceChild(name + "_" + i, CubeListBuilder.create()
                            .texOffs(COPPER_U, COPPER_V).addBox(-segmentLength / 2.0F, -thickness / 2.0F,
                                    -depth / 2.0F, segmentLength, thickness, depth)
                            .texOffs(IRON_U, IRON_V).addBox(-segmentLength / 2.0F, -thickness * 0.18F,
                                    -depth * 0.65F, segmentLength, thickness * 0.36F, depth * 1.3F),
                    PartPose.offsetAndRotation(x, y, centerZ, 0.0F, 0.0F,
                            (float) (angle + Math.PI / 2.0D)));
        }
    }

    /** Open toothed gear with a hub, rim and spokes, rather than a solid square. */
    private static void addGear(PartDefinition parent, String name, float x, float y, float z,
                                float radius, int teeth) {
        PartDefinition gear = parent.addOrReplaceChild(name, CubeListBuilder.create()
                        .texOffs(DARK_U, DARK_V).addBox(-1.6F, -1.6F, -1.0F, 3.2F, 3.2F, 2.0F)
                        .texOffs(COPPER_U, COPPER_V).addBox(-0.9F, -0.9F, -1.4F, 1.8F, 1.8F, 2.8F),
                PartPose.offset(x, y, z));
        addLoop(gear, "rim", 0.0F, 0.0F, 0.0F, radius * 0.72F, 8, 1.3F, 1.8F);
        for (int i = 0; i < teeth; i++) {
            double angle = i * Math.PI * 2.0D / teeth;
            gear.addOrReplaceChild("tooth_" + i, CubeListBuilder.create()
                            .texOffs(COPPER_U, COPPER_V).addBox(-1.4F, -0.8F, -1.0F, 2.8F, 1.6F, 2.0F)
                            .texOffs(STEEL_U, STEEL_V).addBox(-1.1F, -0.45F, -1.2F, 2.2F, 0.9F, 2.4F),
                    PartPose.offsetAndRotation((float) Math.cos(angle) * radius,
                            (float) Math.sin(angle) * radius, 0.0F, 0.0F, 0.0F, (float) angle));
        }
        for (int i = 0; i < 4; i++) {
            gear.addOrReplaceChild("spoke_" + i, CubeListBuilder.create()
                            .texOffs(IRON_U, IRON_V).addBox(-0.55F, -radius * 0.65F, -0.65F,
                                    1.1F, radius * 1.3F, 1.3F),
                    PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F,
                            (float) (i * Math.PI / 4.0D)));
        }
    }

    private static void addJoint(PartDefinition parent, String name, float x, float y, float z, float size) {
        parent.addOrReplaceChild(name, CubeListBuilder.create()
                        .texOffs(DARK_U, DARK_V).addBox(-size / 2.0F, -size / 2.0F, -size / 2.0F,
                                size, size, size)
                        .texOffs(COPPER_U, COPPER_V).addBox(-size / 2.0F - 0.6F, -0.7F, -0.7F,
                                size + 1.2F, 1.4F, 1.4F)
                        .texOffs(STEEL_U, STEEL_V).addBox(-size / 2.0F - 0.8F, -1.0F, -1.0F,
                                0.8F, 2.0F, 2.0F)
                        .addBox(size / 2.0F, -1.0F, -1.0F, 0.8F, 2.0F, 2.0F),
                PartPose.offset(x, y, z));
    }

    /** Long, thin upper arm and forearm with exposed coils and a wrist claw. */
    private static void addArm(PartDefinition body, String armName, String elbowName,
                               String clawName, float x) {
        PartDefinition arm = body.addOrReplaceChild(armName, CubeListBuilder.create()
                        .texOffs(DARK_U, DARK_V).addBox(-1.1F, 0.0F, -1.1F, 2.2F, 22.0F, 2.2F)
                        .texOffs(IRON_U, IRON_V).addBox(-1.8F, 0.0F, -1.8F, 3.6F, 3.0F, 3.6F)
                        .texOffs(COPPER_U, COPPER_V).addBox(-1.6F, 18.0F, -1.6F, 3.2F, 2.5F, 3.2F),
                PartPose.offset(x, -35.0F, 0.0F));
        addJoint(arm, "shoulder_joint", 0.0F, 0.0F, 0.0F, 3.8F);
        addSpring(arm, "spring", 0.0F, 4.0F, 0.0F, 14.0F, 1.65F);
        PartDefinition elbow = arm.addOrReplaceChild(elbowName, CubeListBuilder.create()
                        .texOffs(IRON_U, IRON_V).addBox(-1.0F, 0.0F, -1.0F, 2.0F, 18.0F, 2.0F)
                        .texOffs(COPPER_U, COPPER_V).addBox(-1.8F, 0.0F, -1.8F, 3.6F, 3.0F, 3.6F)
                        .texOffs(COPPER_U, COPPER_V).addBox(-1.5F, 15.0F, -1.5F, 3.0F, 2.0F, 3.0F),
                PartPose.offset(0.0F, 22.0F, 0.0F));
        addJoint(elbow, "elbow_joint", 0.0F, 0.0F, 0.0F, 3.8F);
        addSpring(elbow, "spring", 0.0F, 3.0F, 0.0F, 12.0F, 1.5F);
        addClaw(elbow, clawName);
    }

    /** Three separately jointed, curved fingers; no mitten or solid claw block. */
    private static void addClaw(PartDefinition elbow, String name) {
        PartDefinition claw = elbow.addOrReplaceChild(name, CubeListBuilder.create()
                        .texOffs(DARK_U, DARK_V).addBox(-3.2F, 0.0F, -1.8F, 6.4F, 3.5F, 3.6F)
                        .texOffs(COPPER_U, COPPER_V).addBox(-3.6F, 0.0F, -2.0F, 7.2F, 1.2F, 4.0F)
                        .texOffs(IRON_U, IRON_V).addBox(-1.2F, 2.5F, -1.2F, 2.4F, 2.5F, 2.4F),
                PartPose.offset(0.0F, 14.0F, 0.0F));
        for (int i = 0; i < 3; i++) {
            PartDefinition base = claw.addOrReplaceChild("finger_" + i, CubeListBuilder.create()
                            .texOffs(IRON_U, IRON_V).addBox(-0.65F, 0.0F, -0.7F, 1.3F, 5.0F, 1.4F)
                            .texOffs(COPPER_U, COPPER_V).addBox(-0.9F, 0.0F, -0.9F, 1.8F, 1.4F, 1.8F),
                    PartPose.offset((i - 1) * 2.3F, 2.0F, 0.0F));
            PartDefinition middle = base.addOrReplaceChild("middle", CubeListBuilder.create()
                            .texOffs(DARK_U, DARK_V).addBox(-0.55F, 0.0F, -0.6F, 1.1F, 4.5F, 1.2F)
                            .texOffs(COPPER_U, COPPER_V).addBox(-0.8F, 0.0F, -0.8F, 1.6F, 1.2F, 1.6F),
                    PartPose.offset(0.0F, 4.5F, 0.0F));
            middle.addOrReplaceChild("tip", CubeListBuilder.create()
                            .texOffs(IRON_U, IRON_V).addBox(-0.45F, 0.0F, -0.5F, 0.9F, 4.0F, 1.0F)
                            .texOffs(STEEL_U, STEEL_V).addBox(-0.25F, 3.0F, -1.2F, 0.5F, 2.0F, 1.0F),
                    PartPose.offset(0.0F, 4.0F, 0.0F));
        }
    }

    /** Long sprung legs, mechanical knees and broad three-toed iron feet. */
    private static void addLeg(PartDefinition root, String legName, String kneeName,
                               String footName, float x) {
        PartDefinition leg = root.addOrReplaceChild(legName, CubeListBuilder.create()
                        .texOffs(DARK_U, DARK_V).addBox(-1.1F, 0.0F, -1.1F, 2.2F, 23.0F, 2.2F)
                        .texOffs(COPPER_U, COPPER_V).addBox(-2.0F, 0.0F, -2.0F, 4.0F, 3.0F, 4.0F)
                        .texOffs(IRON_U, IRON_V).addBox(-1.5F, 20.0F, -1.5F, 3.0F, 2.0F, 3.0F),
                PartPose.offset(x, HIP_Y, 0.0F));
        addJoint(leg, "hip_joint", 0.0F, 0.0F, 0.0F, 4.0F);
        addSpring(leg, "spring", 0.0F, 4.0F, 0.0F, 16.0F, 1.7F);
        PartDefinition knee = leg.addOrReplaceChild(kneeName, CubeListBuilder.create()
                        .texOffs(IRON_U, IRON_V).addBox(-1.0F, 0.0F, -1.0F, 2.0F, 19.0F, 2.0F)
                        .texOffs(COPPER_U, COPPER_V).addBox(-2.2F, 0.0F, -2.2F, 4.4F, 3.2F, 4.4F)
                        .texOffs(COPPER_U, COPPER_V).addBox(-1.6F, 16.0F, -1.6F, 3.2F, 2.0F, 3.2F),
                PartPose.offset(0.0F, 23.0F, 0.0F));
        addJoint(knee, "knee_joint", 0.0F, 0.0F, 0.0F, 4.2F);
        addSpring(knee, "spring", 0.0F, 3.0F, 0.0F, 14.0F, 1.55F);
        PartDefinition foot = knee.addOrReplaceChild(footName, CubeListBuilder.create()
                        .texOffs(DARK_U, DARK_V).addBox(-3.2F, 0.0F, -4.5F, 6.4F, 3.0F, 9.0F)
                        .texOffs(IRON_U, IRON_V).addBox(-3.5F, 3.0F, -5.0F, 7.0F, 1.0F, 10.0F)
                        .texOffs(COPPER_U, COPPER_V).addBox(-2.8F, 0.0F, 3.5F, 5.6F, 2.0F, 2.5F)
                        .texOffs(PATINA_U, PATINA_V).addBox(-2.5F, 1.0F, -4.8F, 5.0F, 1.2F, 1.2F),
                PartPose.offset(0.0F, 19.0F, 0.0F));
        for (int i = 0; i < 3; i++) {
            foot.addOrReplaceChild("toe_" + i, CubeListBuilder.create()
                            .texOffs(IRON_U, IRON_V).addBox(-0.85F, 0.0F, -3.0F, 1.7F, 1.8F, 3.2F)
                            .texOffs(COPPER_U, COPPER_V).addBox(-0.85F, 0.0F, -3.2F, 1.7F, 0.8F, 1.0F),
                    PartPose.offset((i - 1) * 2.1F, 0.0F, -4.8F));
        }
    }

    /** Dense square-helix coils with a dark core and copper collars. */
    private static void addSpring(PartDefinition parent, String name, float x, float y, float z,
                                  float length, float radius) {
        CubeListBuilder builder = CubeListBuilder.create()
                .texOffs(DARK_U, DARK_V).addBox(-0.45F, 0.0F, -0.45F, 0.9F, length, 0.9F);
        int coils = Math.max(5, (int) (length / 1.7F));
        for (int i = 0; i < coils; i++) {
            float yy = i * length / coils;
            float offset = i % 2 == 0 ? 0.35F : -0.35F;
            int u = i % 3 == 0 ? COPPER_U : STEEL_U;
            int v = i % 3 == 0 ? COPPER_V : STEEL_V;
            builder.texOffs(u, v)
                    .addBox(-radius + offset, yy, -radius, radius * 2.0F, 0.55F, 0.55F)
                    .addBox(-radius + offset, yy, radius - 0.55F, radius * 2.0F, 0.55F, 0.55F)
                    .addBox(-radius, yy, -radius + offset, 0.55F, 0.55F, radius * 2.0F)
                    .addBox(radius - 0.55F, yy, -radius + offset, 0.55F, 0.55F, radius * 2.0F);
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
        float verticalScale = height * 16.0F / REST_HEIGHT;
        this.root.yScale = verticalScale;
        this.root.y = GROUND_Y * (1.0F - verticalScale);

        SpringLoadedOldManEntity.State state = entity.getState();
        String animation = entity.getAnimationName();
        boolean statue = state == SpringLoadedOldManEntity.State.OBSERVE
                || state == SpringLoadedOldManEntity.State.RELEASING
                || state == SpringLoadedOldManEntity.State.WINDUP
                || state == SpringLoadedOldManEntity.State.STUNNED
                || state == SpringLoadedOldManEntity.State.WAITING;
        float walk = statue ? 0.0F : Mth.clamp(limbSwingAmount, 0.0F, 1.0F);
        float stride = Mth.cos(limbSwing) * walk;
        float sprint = animation.equals("sprint_tall") || animation.equals("dash_strike") ? 1.0F : 0.0F;
        float crawl = animation.equals("crawl_folded") ? 1.0F : 0.0F;
        float idle = state == SpringLoadedOldManEntity.State.OBSERVE
                ? Mth.sin(ageInTicks * 0.08F) * 0.025F : 0.0F;

        // A permanent forward hunch is part of the silhouette, including idle.
        this.body.y = HIP_Y + 6.0F * fold + 8.0F * crouch;
        this.body.z = -1.8F - 1.5F * fold;
        this.body.xRot = 0.20F + idle + 0.78F * fold + 0.28F * crouch + 0.10F * sprint;
        this.body.zRot = stride * 0.025F * (1.0F - fold);
        this.head.yRot = netHeadYaw * DEG_TO_RAD * 0.55F;
        this.head.xRot = -0.10F - this.body.xRot * 0.30F + headPitch * DEG_TO_RAD * 0.35F;
        this.head.zRot = -0.04F + idle * 0.5F;

        this.leftLeg.xRot = stride * (0.42F + sprint * 0.20F) - 0.10F - 0.68F * fold - 0.38F * crouch;
        this.rightLeg.xRot = -stride * (0.42F + sprint * 0.20F) - 0.10F - 0.68F * fold - 0.38F * crouch;
        this.leftKnee.xRot = 0.16F + Math.max(0.0F, -stride) * 0.50F + 1.05F * fold + 0.75F * crouch;
        this.rightKnee.xRot = 0.16F + Math.max(0.0F, stride) * 0.50F + 1.05F * fold + 0.75F * crouch;
        this.leftFoot.xRot = -(this.leftLeg.xRot + this.leftKnee.xRot) * 0.85F;
        this.rightFoot.xRot = -(this.rightLeg.xRot + this.rightKnee.xRot) * 0.85F;

        this.leftArm.xRot = 0.08F - stride * 0.30F - 0.22F * fold - 0.48F * crouch;
        this.rightArm.xRot = 0.08F + stride * 0.30F - 0.22F * fold - 0.48F * crouch;
        this.leftArm.zRot = -0.12F - 0.18F * fold;
        this.rightArm.zRot = 0.12F + 0.18F * fold;
        this.leftElbow.xRot = -0.20F - 0.55F * fold - 0.35F * crouch;
        this.rightElbow.xRot = -0.20F - 0.55F * fold - 0.35F * crouch;
        this.leftClaw.xRot = 0.12F + crawl * 0.25F;
        this.rightClaw.xRot = 0.12F + crawl * 0.25F;
        // Turn the palms toward the thighs. The finger row then runs front-to-
        // back and the existing negative X curls point inward, not outward.
        this.leftClaw.yRot = (float) (Math.PI * 0.5D);
        this.rightClaw.yRot = (float) (-Math.PI * 0.5D);

        if (state == SpringLoadedOldManEntity.State.DASH
                || state == SpringLoadedOldManEntity.State.LEAP) {
            this.body.xRot += 0.30F;
            this.leftArm.xRot = -1.25F;
            this.rightArm.xRot = -1.25F;
            this.leftElbow.xRot = -0.10F;
            this.rightElbow.xRot = -0.10F;
            this.leftClaw.xRot = -0.45F;
            this.rightClaw.xRot = -0.45F;
        } else if (state == SpringLoadedOldManEntity.State.STUNNED) {
            float progress = entity.getStateProgress(partialTick);
            this.root.x = Mth.sin(ageInTicks * 2.4F) * 0.8F * (1.0F - progress);
            this.body.zRot += Mth.sin(ageInTicks * 1.9F) * 0.12F * (1.0F - progress);
            this.head.xRot += 0.45F;
            this.leftArm.zRot -= 0.35F;
            this.rightArm.zRot += 0.35F;
        }

        float clawCurl = state == SpringLoadedOldManEntity.State.DASH
                || state == SpringLoadedOldManEntity.State.LEAP ? -0.30F
                : state == SpringLoadedOldManEntity.State.STUNNED ? 0.75F : 0.12F + crawl * 0.25F;
        for (int i = 0; i < this.fingerBases.size(); i++) {
            this.fingerBases.get(i).xRot = -0.10F - clawCurl * 0.20F;
            this.fingerBases.get(i).zRot = (i % 3 - 1) * 0.12F;
            this.fingerMiddles.get(i).xRot = -0.28F - clawCurl * 0.35F;
            this.fingerTips.get(i).xRot = -0.48F - clawCurl * 0.50F;
        }

        float keySpeed = state == SpringLoadedOldManEntity.State.WINDUP
                || state == SpringLoadedOldManEntity.State.DASH
                || state == SpringLoadedOldManEntity.State.RELEASING ? 0.52F : 0.025F;
        this.key.zRot = ageInTicks * keySpeed;
        this.leftGear.zRot = ageInTicks * 0.08F;
        this.rightGear.zRot = -ageInTicks * 0.11F;
        this.backGear.zRot = -ageInTicks * 0.07F;
        float compression = Math.max(0.45F, 1.0F - 0.42F * crouch - 0.18F * fold);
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
        this.body.y = HIP_Y;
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
        this.backGear.zRot = 0.0F;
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
        resetFingerPose();
    }

    private void resetFingerPose() {
        for (int i = 0; i < this.fingerBases.size(); i++) {
            this.fingerBases.get(i).xRot = -0.124F;
            this.fingerBases.get(i).yRot = 0.0F;
            this.fingerBases.get(i).zRot = (i % 3 - 1) * 0.12F;
            this.fingerMiddles.get(i).xRot = -0.322F;
            this.fingerMiddles.get(i).yRot = 0.0F;
            this.fingerMiddles.get(i).zRot = 0.0F;
            this.fingerTips.get(i).xRot = -0.54F;
            this.fingerTips.get(i).yRot = 0.0F;
            this.fingerTips.get(i).zRot = 0.0F;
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
