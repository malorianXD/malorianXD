package com.malorianxd.brassdiver.client.model;

import com.malorianxd.brassdiver.BrassDiverMod;
import com.malorianxd.brassdiver.entity.SpringLoadedOldManEntity;
import com.malorianxd.brassdiver.util.OldManAnimationMath;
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
    private static final float GROUND_Y = OldManAnimationMath.GROUND_Y;
    private static final float REST_HEIGHT = 104.0F;
    private static final float HIP_Y = OldManAnimationMath.REST_HIP_Y;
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
    private final List<ModelPart> toes = new ArrayList<>();
    private final ModelPart spineSpring;
    private final ModelPart neckSpring;
    private final ModelPart leftArmSpring;
    private final ModelPart rightArmSpring;
    private final ModelPart leftElbowSpring;
    private final ModelPart rightElbowSpring;
    private final ModelPart leftLegSpring;
    private final ModelPart rightLegSpring;
    private final ModelPart leftKneeSpring;
    private final ModelPart rightKneeSpring;
    private float keyAngle;
    private float leftGearAngle;
    private float rightGearAngle;
    private float lastMechanismAge = Float.NaN;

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
        collectToes(this.leftFoot);
        collectToes(this.rightFoot);
        this.spineSpring = this.body.getChild("spine_spring");
        this.neckSpring = this.body.getChild("neck_spring");
        this.leftArmSpring = this.leftArm.getChild("spring");
        this.rightArmSpring = this.rightArm.getChild("spring");
        this.leftElbowSpring = this.leftElbow.getChild("spring");
        this.rightElbowSpring = this.rightElbow.getChild("spring");
        this.leftLegSpring = this.leftLeg.getChild("spring");
        this.rightLegSpring = this.rightLeg.getChild("spring");
        this.leftKneeSpring = this.leftKnee.getChild("spring");
        this.rightKneeSpring = this.rightKnee.getChild("spring");
    }

    private void collectToes(ModelPart foot) {
        for (int i = 0; i < 3; i++) {
            this.toes.add(foot.getChild("toe_" + i));
        }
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
        float progress = entity.getStateProgress(partialTick);
        float attack = Mth.clamp(entity.getAttackAnim(partialTick), 0.0F, 1.0F);
        boolean hunting = state == SpringLoadedOldManEntity.State.HUNT;
        float walk = hunting ? Mth.clamp(limbSwingAmount * 1.8F, 0.0F, 1.0F) : 0.0F;
        float sprint = hunting && animation.equals("sprint_tall") ? 1.0F : 0.0F;
        float crawl = hunting ? fold : 0.0F;
        float phase = limbSwing;
        float rightPhase = phase + (float) Math.PI;
        float stride = Mth.sin(phase) * walk;
        float idle = state == SpringLoadedOldManEntity.State.OBSERVE
                ? Mth.sin(ageInTicks * 0.08F) * 0.025F : 0.0F;
        float hipOffset = hunting ? OldManAnimationMath.gaitHipOffset(phase, walk, sprint) : 0.0F;
        float observeBob = state == SpringLoadedOldManEntity.State.OBSERVE
                || state == SpringLoadedOldManEntity.State.WAITING
                ? Mth.sin(ageInTicks * 0.06F) * 0.18F : 0.0F;
        float hipY = HIP_Y + 6.0F * fold + 8.0F * crouch + hipOffset + observeBob;

        // The hips, torso and both leg roots share the same bob. IK then keeps
        // the stance sole on the ground instead of sliding the whole model.
        this.body.y = hipY;
        this.leftLeg.y = hipY;
        this.rightLeg.y = hipY;
        this.body.z = -1.8F - 1.5F * fold;
        this.body.xRot = 0.20F + idle + 0.78F * fold + 0.28F * crouch + 0.10F * sprint * walk;
        this.body.yRot = -stride * 0.035F * (1.0F - fold);
        this.body.zRot = stride * 0.045F * (1.0F - fold) + idle * 0.5F;
        this.head.yRot = netHeadYaw * DEG_TO_RAD * 0.65F;
        this.head.xRot = -0.10F - this.body.xRot * 0.45F + headPitch * DEG_TO_RAD * 0.35F;
        this.head.zRot = -0.04F - this.body.zRot * 0.65F + idle;

        float restHip = -0.10F - 0.68F * fold - 0.38F * crouch;
        float restKnee = 0.16F + 1.05F * fold + 0.75F * crouch;
        this.leftLeg.xRot = restHip;
        this.rightLeg.xRot = restHip;
        this.leftKnee.xRot = restKnee;
        this.rightKnee.xRot = restKnee;
        this.leftFoot.xRot = -(restHip + restKnee) * 0.90F;
        this.rightFoot.xRot = -(restHip + restKnee) * 0.90F;
        this.leftLeg.zRot = -0.025F * walk;
        this.rightLeg.zRot = 0.025F * walk;

        this.leftArm.xRot = 0.08F - stride * 0.38F - 0.22F * fold - 0.48F * crouch;
        this.rightArm.xRot = 0.08F + stride * 0.38F - 0.22F * fold - 0.48F * crouch;
        this.leftArm.zRot = -0.12F - 0.18F * fold - 0.04F * walk;
        this.rightArm.zRot = 0.12F + 0.18F * fold + 0.04F * walk;
        this.leftElbow.xRot = -0.20F - 0.55F * fold - 0.35F * crouch
                - Math.max(0.0F, stride) * 0.35F * walk;
        this.rightElbow.xRot = -0.20F - 0.55F * fold - 0.35F * crouch
                - Math.max(0.0F, -stride) * 0.35F * walk;
        this.leftClaw.xRot = 0.12F + 0.25F * crawl;
        this.rightClaw.xRot = 0.12F + 0.25F * crawl;
        this.leftClaw.zRot = stride * 0.08F;
        this.rightClaw.zRot = -stride * 0.08F;
        // Palms stay toward the thighs; all attack curls inherit this orientation.
        this.leftClaw.yRot = (float) (Math.PI * 0.5D);
        this.rightClaw.yRot = (float) (-Math.PI * 0.5D);

        if (walk > 0.0001F && fold < 0.999F) {
            OldManAnimationMath.FootTarget leftTarget = OldManAnimationMath.gaitFoot(phase, walk, sprint);
            OldManAnimationMath.FootTarget rightTarget = OldManAnimationMath.gaitFoot(rightPhase, walk, sprint);
            OldManAnimationMath.LegPose leftPose = OldManAnimationMath.solveLeg(hipY, 0.0D,
                    leftTarget.ankleY, leftTarget.ankleZ, leftTarget.pitch);
            OldManAnimationMath.LegPose rightPose = OldManAnimationMath.solveLeg(hipY, 0.0D,
                    rightTarget.ankleY, rightTarget.ankleZ, rightTarget.pitch);
            float ikWeight = walk * (1.0F - fold);
            applyLegPose(this.leftLeg, this.leftKnee, this.leftFoot, leftPose, ikWeight);
            applyLegPose(this.rightLeg, this.rightKnee, this.rightFoot, rightPose, ikWeight);
        }

        if (crawl > 0.0001F) {
            float crawlStride = Mth.sin(phase) * walk;
            float leftHip = -0.68F + crawlStride * 0.38F * walk;
            float rightHip = -0.68F - crawlStride * 0.38F * walk;
            float leftKnee = 1.15F + Math.max(0.0F, -crawlStride) * 0.65F * walk;
            float rightKnee = 1.15F + Math.max(0.0F, crawlStride) * 0.65F * walk;
            applyLegPose(this.leftLeg, this.leftKnee, this.leftFoot,
                    new OldManAnimationMath.LegPose(leftHip, leftKnee, -(leftHip + leftKnee) * 0.90F), crawl);
            applyLegPose(this.rightLeg, this.rightKnee, this.rightFoot,
                    new OldManAnimationMath.LegPose(rightHip, rightKnee, -(rightHip + rightKnee) * 0.90F), crawl);
            this.leftLeg.zRot = Mth.lerp(crawl, this.leftLeg.zRot, -0.10F);
            this.rightLeg.zRot = Mth.lerp(crawl, this.rightLeg.zRot, 0.10F);
            this.leftArm.xRot = Mth.lerp(crawl, this.leftArm.xRot, -0.20F - crawlStride * 0.55F * walk);
            this.rightArm.xRot = Mth.lerp(crawl, this.rightArm.xRot, -0.20F + crawlStride * 0.55F * walk);
            this.leftElbow.xRot = Mth.lerp(crawl, this.leftElbow.xRot,
                    -0.75F - Math.max(0.0F, crawlStride) * 0.45F * walk);
            this.rightElbow.xRot = Mth.lerp(crawl, this.rightElbow.xRot,
                    -0.75F - Math.max(0.0F, -crawlStride) * 0.45F * walk);
            this.leftClaw.xRot = Mth.lerp(crawl, this.leftClaw.xRot, 0.30F + crawlStride * 0.20F);
            this.rightClaw.xRot = Mth.lerp(crawl, this.rightClaw.xRot, 0.30F - crawlStride * 0.20F);
        }

        switch (state) {
            case OBSERVE, WAITING -> applyObservationIdle(ageInTicks);
            case RELEASING -> applyRelease(progress, ageInTicks);
            case WINDUP -> applyWindup(progress, ageInTicks, hipY);
            case DASH -> applyDash(progress, hipY);
            case LEAP -> applyLeap(progress);
            case STUNNED -> applyStunned(progress, ageInTicks);
            case HUNT -> {
                // Locomotion and the ordinary claw overlay below own this state.
            }
        }
        if (hunting && attack > 0.0001F) {
            applyClawAttack(attack);
        }

        float hurt = entity.hurtTime > 0 ? Mth.clamp(entity.hurtTime / 10.0F, 0.0F, 1.0F) : 0.0F;
        float death = Mth.clamp(entity.deathTime / 20.0F, 0.0F, 1.0F);
        applyHurtAndDeath(hurt, death, ageInTicks);
        applyToes(state, ageInTicks, phase, walk, fold, progress, hurt, death);
        applyFingers(state, ageInTicks, phase, walk, fold, attack, progress, hurt, death);
        applySprings(state, ageInTicks, phase, walk, fold, crouch, progress, death);
        advanceMechanisms(state, ageInTicks, walk, progress, death);
    }

    private void applyObservationIdle(float age) {
        this.body.zRot += Mth.sin(age * 0.04F) * 0.025F;
        this.head.yRot += Mth.sin(age * 0.035F) * 0.08F;
        this.head.zRot += Mth.sin(age * 0.05F) * 0.025F;
        this.leftElbow.xRot += Mth.sin(age * 0.07F) * 0.035F;
        this.rightElbow.xRot -= Mth.sin(age * 0.07F) * 0.035F;
    }

    private void applyRelease(float progress, float age) {
        float charge = Mth.sin(progress * (float) Math.PI);
        float shudder = Mth.sin(age * 2.3F) * 0.035F * charge;
        this.body.xRot += 0.16F * charge + shudder;
        this.body.zRot += shudder;
        this.head.xRot -= 0.12F * charge;
        this.leftArm.xRot = Mth.lerp(charge, this.leftArm.xRot, 0.72F);
        this.rightArm.xRot = Mth.lerp(charge, this.rightArm.xRot, 0.72F);
        this.leftArm.zRot = Mth.lerp(charge, this.leftArm.zRot, -0.30F);
        this.rightArm.zRot = Mth.lerp(charge, this.rightArm.zRot, 0.30F);
        this.leftElbow.xRot = Mth.lerp(charge, this.leftElbow.xRot, -1.05F);
        this.rightElbow.xRot = Mth.lerp(charge, this.rightElbow.xRot, -1.05F);
        this.leftClaw.xRot = Mth.lerp(charge, this.leftClaw.xRot, -0.25F);
        this.rightClaw.xRot = Mth.lerp(charge, this.rightClaw.xRot, -0.25F);
    }

    private void applyWindup(float progress, float age, float hipY) {
        float ease = OldManAnimationMath.smoothStep(0.0F, 1.0F, progress);
        float tremble = Mth.sin(age * 2.2F) * 0.025F * ease * ease;
        this.body.xRot = Mth.lerp(ease, this.body.xRot, 0.72F) + tremble;
        this.body.zRot += tremble;
        this.head.xRot = Mth.lerp(ease, this.head.xRot, -0.16F);
        this.head.zRot -= tremble;
        this.leftArm.xRot = Mth.lerp(ease, this.leftArm.xRot, 0.95F);
        this.rightArm.xRot = Mth.lerp(ease, this.rightArm.xRot, 0.95F);
        this.leftArm.zRot = Mth.lerp(ease, this.leftArm.zRot, -0.42F);
        this.rightArm.zRot = Mth.lerp(ease, this.rightArm.zRot, 0.42F);
        this.leftElbow.xRot = Mth.lerp(ease, this.leftElbow.xRot, -1.25F);
        this.rightElbow.xRot = Mth.lerp(ease, this.rightElbow.xRot, -1.25F);
        this.leftClaw.xRot = Mth.lerp(ease, this.leftClaw.xRot, -0.55F);
        this.rightClaw.xRot = Mth.lerp(ease, this.rightClaw.xRot, -0.55F);
        OldManAnimationMath.LegPose left = OldManAnimationMath.solveLeg(hipY, 0.0D, 20.0D, -5.0D, 0.0D);
        OldManAnimationMath.LegPose right = OldManAnimationMath.solveLeg(hipY, 0.0D, 20.0D, 5.0D, 0.0D);
        applyLegPose(this.leftLeg, this.leftKnee, this.leftFoot, left, ease);
        applyLegPose(this.rightLeg, this.rightKnee, this.rightFoot, right, ease);
        this.leftLeg.zRot = Mth.lerp(ease, this.leftLeg.zRot, -0.12F);
        this.rightLeg.zRot = Mth.lerp(ease, this.rightLeg.zRot, 0.12F);
    }

    private void applyDash(float progress, float hipY) {
        float extend = OldManAnimationMath.smoothStep(0.04F, 0.34F, progress);
        float recover = OldManAnimationMath.smoothStep(0.78F, 1.0F, progress);
        OldManAnimationMath.LegPose left = lerpPose(
                OldManAnimationMath.solveLeg(hipY, 0.0D, 20.0D, -5.0D, 0.0D),
                new OldManAnimationMath.LegPose(-0.95F, 0.38F, 0.69F), extend);
        OldManAnimationMath.LegPose right = lerpPose(
                OldManAnimationMath.solveLeg(hipY, 0.0D, 20.0D, 5.0D, 0.0D),
                new OldManAnimationMath.LegPose(0.78F, 1.05F, -2.01F), extend);
        OldManAnimationMath.LegPose rest = new OldManAnimationMath.LegPose(-0.10F, 0.16F, -0.06F);
        applyLegPose(this.leftLeg, this.leftKnee, this.leftFoot, lerpPose(left, rest, recover), 1.0F);
        applyLegPose(this.rightLeg, this.rightKnee, this.rightFoot, lerpPose(right, rest, recover), 1.0F);

        this.body.xRot = Mth.lerp(extend, 0.72F, 0.60F);
        this.body.xRot = Mth.lerp(recover, this.body.xRot, 0.24F);
        this.body.yRot = -Mth.sin(progress * (float) Math.PI) * 0.08F;
        this.head.xRot = Mth.lerp(extend, -0.16F, -0.30F);
        this.leftArm.xRot = Mth.lerp(recover, Mth.lerp(extend, 0.95F, -1.30F), 0.08F);
        this.rightArm.xRot = Mth.lerp(recover, Mth.lerp(extend, 0.95F, -1.55F), 0.08F);
        this.leftArm.zRot = Mth.lerp(recover, Mth.lerp(extend, -0.42F, -0.10F), -0.12F);
        this.rightArm.zRot = Mth.lerp(recover, Mth.lerp(extend, 0.42F, 0.10F), 0.12F);
        this.leftElbow.xRot = Mth.lerp(recover, Mth.lerp(extend, -1.25F, -0.18F), -0.20F);
        this.rightElbow.xRot = Mth.lerp(recover, Mth.lerp(extend, -1.25F, -0.06F), -0.20F);
        this.leftClaw.xRot = Mth.lerp(recover, Mth.lerp(extend, -0.55F, -0.38F), 0.12F);
        this.rightClaw.xRot = Mth.lerp(recover, Mth.lerp(extend, -0.55F, -0.38F), 0.12F);
    }

    private void applyLeap(float progress) {
        float weight = OldManAnimationMath.smoothStep(0.0F, 0.12F, progress)
                * (1.0F - OldManAnimationMath.smoothStep(0.82F, 1.0F, progress));
        float tuck = Mth.sin(progress * (float) Math.PI);
        float launch = OldManAnimationMath.smoothStep(0.0F, 0.16F, progress)
                * (1.0F - OldManAnimationMath.smoothStep(0.20F, 0.38F, progress));
        float strike = OldManAnimationMath.smoothStep(0.34F, 0.48F, progress)
                * (1.0F - OldManAnimationMath.smoothStep(0.62F, 0.78F, progress));
        this.body.xRot = Mth.lerp(weight, this.body.xRot, 0.20F + 0.38F * tuck + 0.16F * launch);
        this.body.zRot += 0.06F * strike * weight;
        this.head.xRot = Mth.lerp(weight, this.head.xRot, -0.12F - 0.20F * strike);

        float leftHip = -0.10F - 0.72F * tuck + 0.18F * launch;
        float rightHip = -0.10F - 0.58F * tuck + 0.18F * launch;
        float leftKnee = 0.16F + 1.12F * tuck + 0.55F * launch;
        float rightKnee = 0.16F + 0.95F * tuck + 0.55F * launch;
        applyLegPose(this.leftLeg, this.leftKnee, this.leftFoot,
                new OldManAnimationMath.LegPose(leftHip, leftKnee,
                        -(leftHip + leftKnee) - 0.22F * tuck + 0.12F * launch), weight);
        applyLegPose(this.rightLeg, this.rightKnee, this.rightFoot,
                new OldManAnimationMath.LegPose(rightHip, rightKnee,
                        -(rightHip + rightKnee) - 0.22F * tuck + 0.12F * launch), weight);

        this.leftArm.xRot = Mth.lerp(weight, this.leftArm.xRot,
                -0.15F - 0.55F * tuck - 0.50F * strike + 0.35F * launch);
        this.rightArm.xRot = Mth.lerp(weight, this.rightArm.xRot,
                -0.15F - 0.75F * tuck - 0.90F * strike + 0.35F * launch);
        this.leftArm.zRot = Mth.lerp(weight, this.leftArm.zRot, -0.12F - 0.18F * tuck);
        this.rightArm.zRot = Mth.lerp(weight, this.rightArm.zRot, 0.12F + 0.18F * tuck);
        this.leftElbow.xRot = Mth.lerp(weight, this.leftElbow.xRot,
                -0.20F - 0.75F * tuck + 0.55F * strike);
        this.rightElbow.xRot = Mth.lerp(weight, this.rightElbow.xRot,
                -0.20F - 0.90F * tuck + 0.75F * strike);
        this.leftClaw.xRot = Mth.lerp(weight, this.leftClaw.xRot, -0.10F - 0.35F * strike + 0.15F * tuck);
        this.rightClaw.xRot = Mth.lerp(weight, this.rightClaw.xRot, -0.10F - 0.35F * strike + 0.15F * tuck);
    }

    private void applyStunned(float progress, float age) {
        float weight = 1.0F - OldManAnimationMath.smoothStep(0.68F, 1.0F, progress);
        float decay = 1.0F - progress;
        float wobble = Mth.sin(age * 1.9F) * decay;
        this.root.x = Mth.sin(age * 2.4F) * 0.8F * decay;
        this.root.z = Mth.sin(age * 1.7F) * 0.25F * decay;
        this.body.xRot = Mth.lerp(weight, this.body.xRot, 0.68F + 0.08F * wobble);
        this.body.yRot = Mth.lerp(weight, this.body.yRot, Mth.sin(age * 1.3F) * 0.10F * decay);
        this.body.zRot = Mth.lerp(weight, this.body.zRot, 0.16F * wobble);
        this.head.xRot = Mth.lerp(weight, this.head.xRot, 0.42F + 0.08F * wobble);
        this.head.zRot = Mth.lerp(weight, this.head.zRot, 0.14F + 0.05F * wobble);

        float leftHip = -0.38F;
        float rightHip = 0.20F;
        float leftKnee = 0.88F + 0.08F * wobble;
        float rightKnee = 0.38F - 0.06F * wobble;
        applyLegPose(this.leftLeg, this.leftKnee, this.leftFoot,
                new OldManAnimationMath.LegPose(leftHip, leftKnee, -(leftHip + leftKnee) * 0.90F), weight);
        applyLegPose(this.rightLeg, this.rightKnee, this.rightFoot,
                new OldManAnimationMath.LegPose(rightHip, rightKnee, -(rightHip + rightKnee) * 0.90F), weight);
        this.leftArm.xRot = Mth.lerp(weight, this.leftArm.xRot, 0.32F + 0.12F * wobble);
        this.rightArm.xRot = Mth.lerp(weight, this.rightArm.xRot, -0.18F - 0.12F * wobble);
        this.leftArm.zRot = Mth.lerp(weight, this.leftArm.zRot, -0.48F);
        this.rightArm.zRot = Mth.lerp(weight, this.rightArm.zRot, 0.55F);
        this.leftElbow.xRot = Mth.lerp(weight, this.leftElbow.xRot, -0.62F + 0.12F * wobble);
        this.rightElbow.xRot = Mth.lerp(weight, this.rightElbow.xRot, -0.42F - 0.12F * wobble);
        this.leftClaw.xRot = Mth.lerp(weight, this.leftClaw.xRot, 0.35F);
        this.rightClaw.xRot = Mth.lerp(weight, this.rightClaw.xRot, 0.35F);
    }

    private void applyClawAttack(float attack) {
        float wind = OldManAnimationMath.smoothStep(0.0F, 0.28F, attack)
                * (1.0F - OldManAnimationMath.smoothStep(0.70F, 1.0F, attack));
        float rightStrike = Mth.sin(attack * (float) Math.PI);
        float leftAttack = Mth.clamp(attack * 1.15F - 0.10F, 0.0F, 1.0F);
        float leftStrike = Mth.sin(leftAttack * (float) Math.PI);
        this.body.yRot -= 0.18F * rightStrike + 0.08F * leftStrike;
        this.body.xRot += 0.12F * rightStrike;
        this.body.zRot += 0.06F * (rightStrike - leftStrike);
        this.head.yRot -= 0.10F * rightStrike;
        this.rightArm.xRot += 0.55F * wind - 1.65F * rightStrike;
        this.rightArm.zRot = Mth.lerp(rightStrike, this.rightArm.zRot, 0.20F);
        this.rightElbow.xRot += -0.80F * wind + 0.70F * rightStrike;
        this.rightClaw.xRot -= 0.40F * rightStrike;
        this.leftArm.xRot += 0.25F * wind - 0.85F * leftStrike;
        this.leftElbow.xRot += -0.45F * wind + 0.35F * leftStrike;
        this.leftClaw.xRot -= 0.25F * leftStrike;
    }

    private void applyHurtAndDeath(float hurt, float death, float age) {
        if (hurt > 0.0F && death <= 0.0F) {
            float shake = Mth.sin(age * 2.1F) * hurt;
            this.body.xRot += 0.08F * hurt;
            this.body.zRot += 0.09F * shake;
            this.head.xRot += 0.18F * hurt;
            this.leftElbow.xRot -= 0.18F * hurt;
            this.rightElbow.xRot -= 0.18F * hurt;
        }
        if (death > 0.0F) {
            this.body.xRot += 0.70F * death;
            this.body.zRot += 0.18F * death;
            this.head.xRot += 0.50F * death;
            this.leftArm.zRot -= 0.35F * death;
            this.rightArm.zRot += 0.35F * death;
            this.leftElbow.xRot -= 0.35F * death;
            this.rightElbow.xRot -= 0.35F * death;
            this.leftLeg.xRot -= 0.25F * death;
            this.rightLeg.xRot -= 0.25F * death;
            this.leftKnee.xRot += 0.75F * death;
            this.rightKnee.xRot += 0.75F * death;
            this.leftFoot.xRot -= 0.50F * death;
            this.rightFoot.xRot -= 0.50F * death;
        }
    }

    private void applyToes(SpringLoadedOldManEntity.State state, float age, float phase, float walk,
                           float fold, float progress, float hurt, float death) {
        for (int i = 0; i < this.toes.size(); i++) {
            float localPhase = phase + (i < 3 ? 0.0F : (float) Math.PI);
            float swing = Math.max(0.0F, Mth.cos(localPhase)) * walk * (1.0F - fold);
            float toeOff = Math.max(0.0F, -Mth.cos(localPhase)) * walk * (1.0F - fold);
            float rotation = -0.42F * toeOff + 0.10F * swing + 0.28F * fold;
            if (state == SpringLoadedOldManEntity.State.DASH) {
                rotation = 0.28F;
            } else if (state == SpringLoadedOldManEntity.State.LEAP) {
                rotation = 0.35F * Mth.sin(progress * (float) Math.PI);
            } else if (state == SpringLoadedOldManEntity.State.STUNNED) {
                rotation = 0.12F * Mth.sin(age * 1.7F + i) * (1.0F - progress);
            }
            rotation += 0.18F * hurt * (i % 2 == 0 ? 1.0F : -1.0F) + 0.15F * death;
            ModelPart toe = this.toes.get(i);
            toe.xRot = rotation;
            toe.zRot = (i % 3 - 1) * 0.025F * walk;
        }
    }

    private void applyFingers(SpringLoadedOldManEntity.State state, float age, float phase, float walk,
                              float fold, float attack, float progress, float hurt, float death) {
        for (int i = 0; i < this.fingerBases.size(); i++) {
            boolean left = i < 3;
            int finger = i % 3;
            float sidePhase = phase + (left ? 0.0F : (float) Math.PI);
            float open = 0.0F;
            float clench = 0.0F;
            float curl = 0.12F + 0.25F * fold;
            float twitch = 0.025F * Mth.sin(age * 0.07F + i * 0.9F);
            switch (state) {
                case OBSERVE, WAITING -> curl += 0.035F * Mth.sin(age * 0.06F + i);
                case RELEASING -> {
                    open = 0.35F * Mth.sin(progress * (float) Math.PI);
                    clench = 0.70F * OldManAnimationMath.smoothStep(0.55F, 1.0F, progress);
                }
                case WINDUP -> {
                    open = 0.75F * OldManAnimationMath.smoothStep(0.0F, 1.0F, progress);
                    twitch += 0.04F * progress * Mth.sin(age * 2.2F + i);
                }
                case DASH -> {
                    open = 0.75F * (1.0F - OldManAnimationMath.smoothStep(0.18F, 0.42F, progress));
                    clench = 0.95F * OldManAnimationMath.smoothStep(0.28F, 0.48F, progress)
                            * (1.0F - OldManAnimationMath.smoothStep(0.78F, 1.0F, progress));
                }
                case LEAP -> {
                    open = 0.65F * (1.0F - OldManAnimationMath.smoothStep(0.30F, 0.44F, progress));
                    clench = OldManAnimationMath.smoothStep(0.40F, 0.50F, progress)
                            * (1.0F - OldManAnimationMath.smoothStep(0.62F, 0.76F, progress));
                }
                case STUNNED -> {
                    curl = 0.38F;
                    open = 0.20F * (1.0F - progress);
                    twitch += 0.18F * (1.0F - progress) * Mth.sin(age * 1.8F + i * 1.3F);
                }
                case HUNT -> {
                    float sideAttack = left ? Mth.clamp(attack * 1.15F - 0.10F, 0.0F, 1.0F) : attack;
                    float wind = OldManAnimationMath.smoothStep(0.0F, 0.28F, sideAttack)
                            * (1.0F - OldManAnimationMath.smoothStep(0.70F, 1.0F, sideAttack));
                    open = 0.65F * wind;
                    clench = 0.95F * OldManAnimationMath.smoothStep(0.30F, 0.55F, sideAttack)
                            * (1.0F - OldManAnimationMath.smoothStep(0.75F, 1.0F, sideAttack));
                    curl += 0.08F * Math.max(0.0F, Mth.sin(sidePhase)) * walk * (1.0F - fold);
                    clench += 0.30F * Math.max(0.0F, -Mth.cos(sidePhase)) * walk * fold;
                    open += 0.20F * Math.max(0.0F, Mth.cos(sidePhase)) * walk * fold;
                }
            }
            if (left && (state == SpringLoadedOldManEntity.State.DASH
                    || state == SpringLoadedOldManEntity.State.LEAP)) {
                clench *= 0.90F;
            }
            clench *= 1.0F - death;
            open = Math.max(open, 0.85F * death);
            curl += -open + clench + twitch + 0.20F * hurt * Mth.sin(age * 2.2F + i);
            curl = Mth.clamp(curl, -0.75F, 1.35F);
            ModelPart base = this.fingerBases.get(i);
            ModelPart middle = this.fingerMiddles.get(i);
            ModelPart tip = this.fingerTips.get(i);
            base.xRot = -0.10F - 0.28F * curl;
            middle.xRot = -0.28F - 0.55F * curl;
            tip.xRot = -0.48F - 0.85F * curl;
            base.yRot = (finger - 1) * 0.08F * open;
            base.zRot = (finger - 1) * (0.12F + 0.10F * open)
                    + 0.025F * Mth.sin(age * 0.09F + i);
            middle.zRot = (finger - 1) * 0.04F * open;
            tip.zRot = 0.0F;
        }
    }

    private void applySprings(SpringLoadedOldManEntity.State state, float age, float phase, float walk,
                              float fold, float crouch, float progress, float death) {
        float charge = state == SpringLoadedOldManEntity.State.RELEASING
                || state == SpringLoadedOldManEntity.State.WINDUP
                ? Mth.sin(progress * (float) Math.PI)
                : state == SpringLoadedOldManEntity.State.DASH ? 0.35F : 0.0F;
        float loose = state == SpringLoadedOldManEntity.State.STUNNED
                ? 0.08F * Mth.sin(age * 1.4F) * (1.0F - progress) : 0.10F * death;
        float common = -0.18F * charge + loose;
        float step = Mth.sin(phase * 2.0F) * walk;
        setSpring(this.spineSpring, 1.0F - 0.28F * crouch - 0.14F * fold
                - 0.05F * Math.abs(this.body.xRot) + 0.025F * step + common);
        setSpring(this.neckSpring, 1.0F - 0.12F * crouch
                + 0.025F * Mth.sin(age * 0.10F) + common);
        setSpring(this.leftArmSpring, 1.0F - 0.10F * crouch
                - 0.06F * Math.abs(this.leftArm.xRot) * walk + 0.025F * step + common);
        setSpring(this.rightArmSpring, 1.0F - 0.10F * crouch
                - 0.06F * Math.abs(this.rightArm.xRot) * walk - 0.025F * step + common);
        setSpring(this.leftElbowSpring, 1.0F - 0.07F * Math.abs(this.leftElbow.xRot) + common);
        setSpring(this.rightElbowSpring, 1.0F - 0.07F * Math.abs(this.rightElbow.xRot) + common);
        setSpring(this.leftLegSpring, 1.0F - 0.10F * fold
                - 0.05F * Math.abs(this.leftLeg.xRot) * walk + 0.025F * step + common);
        setSpring(this.rightLegSpring, 1.0F - 0.10F * fold
                - 0.05F * Math.abs(this.rightLeg.xRot) * walk - 0.025F * step + common);
        setSpring(this.leftKneeSpring, 1.0F - 0.10F * fold
                - 0.07F * Math.abs(this.leftKnee.xRot) + common);
        setSpring(this.rightKneeSpring, 1.0F - 0.10F * fold
                - 0.07F * Math.abs(this.rightKnee.xRot) + common);
    }

    private static void setSpring(ModelPart spring, float scale) {
        float compression = Mth.clamp(scale, 0.55F, 1.12F);
        float bulge = 1.0F + (1.0F - compression) * 0.12F;
        spring.yScale = compression;
        spring.xScale = bulge;
        spring.zScale = bulge;
    }

    private void advanceMechanisms(SpringLoadedOldManEntity.State state, float age,
                                   float walk, float progress, float death) {
        float delta = Float.isNaN(this.lastMechanismAge) ? 0.0F
                : Mth.clamp(age - this.lastMechanismAge, 0.0F, 2.0F);
        this.lastMechanismAge = age;
        float keySpeed = switch (state) {
            case RELEASING -> 0.30F + 0.50F * progress;
            case WINDUP -> 0.20F + 0.85F * progress;
            case DASH -> 1.10F;
            case LEAP -> 0.55F;
            case STUNNED -> 0.0F;
            case HUNT -> 0.025F + walk * 0.08F;
            case OBSERVE, WAITING -> 0.025F;
        };
        keySpeed *= 1.0F - death;
        this.keyAngle = OldManAnimationMath.wrapAngle(this.keyAngle + delta * keySpeed);
        float gearBoost = keySpeed * 0.35F;
        this.leftGearAngle = OldManAnimationMath.wrapAngle(this.leftGearAngle
                + delta * (0.08F + walk * 0.14F + gearBoost));
        this.rightGearAngle = OldManAnimationMath.wrapAngle(this.rightGearAngle
                - delta * (0.11F + walk * 0.12F + gearBoost * 0.80F));
        float jitter = state == SpringLoadedOldManEntity.State.STUNNED
                ? 0.035F * Mth.sin(age * 2.4F) * (1.0F - progress) : 0.0F;
        this.key.zRot = this.keyAngle + jitter;
        // The key and rear gear share a shaft, so their angles cannot drift apart.
        this.backGear.zRot = this.keyAngle + jitter;
        this.leftGear.zRot = this.leftGearAngle;
        this.rightGear.zRot = this.rightGearAngle;
    }

    private static void applyLegPose(ModelPart leg, ModelPart knee, ModelPart foot,
                                     OldManAnimationMath.LegPose pose, float weight) {
        leg.xRot = Mth.lerp(weight, leg.xRot, pose.hip);
        knee.xRot = Mth.lerp(weight, knee.xRot, pose.knee);
        foot.xRot = Mth.lerp(weight, foot.xRot, pose.foot);
    }

    private static OldManAnimationMath.LegPose lerpPose(OldManAnimationMath.LegPose from,
                                                         OldManAnimationMath.LegPose to, float progress) {
        return new OldManAnimationMath.LegPose(
                Mth.lerp(progress, from.hip, to.hip),
                Mth.lerp(progress, from.knee, to.knee),
                Mth.lerp(progress, from.foot, to.foot));
    }

    private void resetPose() {
        this.root.x = 0.0F;
        this.root.y = 0.0F;
        this.root.z = 0.0F;
        resetLimb(this.root);
        this.root.xScale = 1.0F;
        this.root.yScale = 1.0F;
        this.root.zScale = 1.0F;
        this.body.x = 0.0F;
        this.body.y = HIP_Y;
        this.body.z = 0.0F;
        resetLimb(this.body);
        resetLimb(this.head);
        resetLimb(this.key);
        resetLimb(this.leftGear);
        resetLimb(this.rightGear);
        resetLimb(this.backGear);
        resetLimb(this.leftArm);
        resetLimb(this.rightArm);
        resetLimb(this.leftElbow);
        resetLimb(this.rightElbow);
        resetLimb(this.leftClaw);
        resetLimb(this.rightClaw);
        this.leftLeg.y = HIP_Y;
        this.rightLeg.y = HIP_Y;
        resetLimb(this.leftLeg);
        resetLimb(this.rightLeg);
        resetLimb(this.leftKnee);
        resetLimb(this.rightKnee);
        resetLimb(this.leftFoot);
        resetLimb(this.rightFoot);
        for (ModelPart toe : this.toes) {
            resetLimb(toe);
        }
        for (ModelPart spring : this.springs) {
            spring.xScale = 1.0F;
            spring.yScale = 1.0F;
            spring.zScale = 1.0F;
        }
        resetFingerPose();
    }

    private void resetFingerPose() {
        for (int i = 0; i < this.fingerBases.size(); i++) {
            resetLimb(this.fingerBases.get(i));
            resetLimb(this.fingerMiddles.get(i));
            resetLimb(this.fingerTips.get(i));
            this.fingerBases.get(i).xRot = -0.124F;
            this.fingerBases.get(i).zRot = (i % 3 - 1) * 0.12F;
            this.fingerMiddles.get(i).xRot = -0.322F;
            this.fingerTips.get(i).xRot = -0.54F;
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
