package com.malorianxd.brassdiver.util;

import net.minecraft.world.phys.Vec3;

/**
 * Server-safe procedural animation math for the spring-loaded old man.
 * No client rendering type is referenced so GameTests can verify the joints.
 */
public final class OldManAnimationMath {
    public static final float UPPER_LEG_LENGTH = 23.0F;
    public static final float LOWER_LEG_LENGTH = 19.0F;
    public static final float REST_HIP_Y = -22.0F;
    public static final float REST_ANKLE_Y = 20.0F;
    public static final float FOOT_HEIGHT = 4.0F;
    public static final float GROUND_Y = 24.0F;
    private static final float FULL_TURN = (float) (Math.PI * 2.0D);

    private OldManAnimationMath() {
    }

    /** Result of a two-bone solve in the model's Y-down/Z-back sagittal plane. */
    public static final class LegPose {
        public final float hip;
        public final float knee;
        public final float foot;

        public LegPose(float hip, float knee, float foot) {
            this.hip = hip;
            this.knee = knee;
            this.foot = foot;
        }
    }

    /** A distance-driven foot target; positive lift moves the sole upward. */
    public static final class FootTarget {
        public final float ankleY;
        public final float ankleZ;
        public final float pitch;
        public final float lift;

        public FootTarget(float ankleY, float ankleZ, float pitch, float lift) {
            this.ankleY = ankleY;
            this.ankleZ = ankleZ;
            this.pitch = pitch;
            this.lift = lift;
        }
    }

    /**
     * Solves hip/knee angles for an ankle target and keeps the requested foot
     * pitch. The knee always bends backward, like the reference mechanism.
     */
    public static LegPose solveLeg(double hipY, double hipZ, double ankleY,
                                   double ankleZ, double footPitch) {
        double dy = ankleY - hipY;
        double dz = ankleZ - hipZ;
        double distance = Math.sqrt(dy * dy + dz * dz);
        if (distance < 1.0E-6D) {
            return new LegPose(0.0F, 0.0F, (float) footPitch);
        }
        double minReach = Math.abs(UPPER_LEG_LENGTH - LOWER_LEG_LENGTH) + 0.01D;
        double maxReach = UPPER_LEG_LENGTH + LOWER_LEG_LENGTH;
        double reach = Math.max(minReach, Math.min(maxReach, distance));
        dy *= reach / distance;
        dz *= reach / distance;

        double kneeCos = (reach * reach - UPPER_LEG_LENGTH * UPPER_LEG_LENGTH
                - LOWER_LEG_LENGTH * LOWER_LEG_LENGTH)
                / (2.0D * UPPER_LEG_LENGTH * LOWER_LEG_LENGTH);
        double knee = Math.acos(Math.max(-1.0D, Math.min(1.0D, kneeCos)));
        double targetAngle = Math.atan2(dz, dy);
        double upperOffset = Math.atan2(LOWER_LEG_LENGTH * Math.sin(knee),
                UPPER_LEG_LENGTH + LOWER_LEG_LENGTH * Math.cos(knee));
        double hip = targetAngle - upperOffset;
        float hipAngle = (float) hip;
        float kneeAngle = (float) knee;
        float footAngle = (float) (footPitch - hip - knee);
        return new LegPose(hipAngle, kneeAngle, footAngle);
    }

    /** Forward kinematics used by tests to verify the solved ankle position. */
    public static Vec3 getAnkleOffset(LegPose pose) {
        double upperY = UPPER_LEG_LENGTH * Math.cos(pose.hip);
        double upperZ = UPPER_LEG_LENGTH * Math.sin(pose.hip);
        double lowerAngle = pose.hip + pose.knee;
        double lowerY = LOWER_LEG_LENGTH * Math.cos(lowerAngle);
        double lowerZ = LOWER_LEG_LENGTH * Math.sin(lowerAngle);
        return new Vec3(0.0D, upperY + lowerY, upperZ + lowerZ);
    }

    /** Opposite phases share this heavy body drop so both spread legs stay reachable. */
    public static float gaitHipOffset(float phase, float walk, float sprint) {
        float weight = clamp(walk);
        return weight * (1.2F + 0.8F * clamp(sprint)) * Math.abs(sin(phase));
    }

    /**
     * Foot moves backward with zero lift during stance and forward with lift
     * during swing. This gives a planted foot instead of a sinusoidal skate.
     */
    public static FootTarget gaitFoot(float phase, float walk, float sprint) {
        float weight = clamp(walk);
        float sprintWeight = clamp(sprint);
        float stride = sin(phase);
        float cosine = cos(phase);
        float swing = Math.max(0.0F, cosine);
        float toeOff = Math.max(0.0F, -cosine);
        float lift = swing * weight * (4.0F + 2.0F * sprintWeight);
        float step = weight * (7.0F + 3.0F * sprintWeight);
        float ankleY = REST_ANKLE_Y - lift;
        float ankleZ = -stride * step;
        float pitch = weight * (-0.30F * swing + 0.12F * toeOff);
        return new FootTarget(ankleY, ankleZ, pitch, lift);
    }

    public static float smoothStep(float edge0, float edge1, float value) {
        if (edge0 == edge1) {
            return value < edge0 ? 0.0F : 1.0F;
        }
        float t = clamp((value - edge0) / (edge1 - edge0));
        return t * t * (3.0F - 2.0F * t);
    }

    public static float wrapAngle(float angle) {
        return angle % FULL_TURN;
    }

    private static float clamp(float value) {
        return Math.max(0.0F, Math.min(1.0F, value));
    }

    // Local wrappers keep this helper independent of client classes and make
    // the phase convention explicit at every call site.
    private static float sin(float value) {
        return (float) Math.sin(value);
    }

    private static float cos(float value) {
        return (float) Math.cos(value);
    }
}
