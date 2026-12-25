package com.malorianxd.brassdiver.client;

import com.malorianxd.brassdiver.BrassDiverMod;
import com.malorianxd.brassdiver.network.SonarPulsePacket;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Vector3f;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** Client-only, short-lived presentation of one server sonar snapshot. */
@Mod.EventBusSubscriber(modid = BrassDiverMod.MOD_ID, value = Dist.CLIENT,
        bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class SonarClientPulse {
    private static final double MAX_RING_RADIUS = 32.0D;
    private static final DustParticleOptions RING_DUST =
            new DustParticleOptions(new Vector3f(0.12F, 0.82F, 1.0F), 1.0F);
    private static final List<Pulse> PULSES = new ArrayList<>();
    private static final RenderType ECHO_RENDER_TYPE = new RenderType(
            "brassdiver_sonar_echo", DefaultVertexFormat.POSITION_COLOR,
            VertexFormat.Mode.QUADS, 256, false, true,
            () -> {
                RenderSystem.enableBlend();
                RenderSystem.defaultBlendFunc();
                RenderSystem.disableDepthTest();
                RenderSystem.depthMask(false);
                RenderSystem.disableCull();
                RenderSystem.setShader(GameRenderer::getPositionColorShader);
            },
            () -> {
                RenderSystem.enableDepthTest();
                RenderSystem.depthMask(true);
                RenderSystem.enableCull();
                RenderSystem.disableBlend();
            }) {
    };

    private SonarClientPulse() {
    }

    public static void receive(SonarPulsePacket packet) {
        // Only the owner receives echo data. Replacing the previous pulse also
        // prevents old markers from accumulating into a permanent radar.
        PULSES.clear();
        PULSES.add(new Pulse(packet));
    }

    @SubscribeEvent
    public static void clientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            PULSES.clear();
            return;
        }
        Iterator<Pulse> iterator = PULSES.iterator();
        while (iterator.hasNext()) {
            Pulse pulse = iterator.next();
            pulse.age++;
            spawnRingParticles(minecraft, pulse);
            if (pulse.age >= pulse.durationTicks) {
                iterator.remove();
            }
        }
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || PULSES.isEmpty()) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return;
        }
        Vec3 camera = event.getCamera().getPosition();
        PoseStack poseStack = event.getPoseStack();
        poseStack.pushPose();
        try {
            poseStack.translate(-camera.x, -camera.y, -camera.z);
            BufferBuilder builder = new BufferBuilder(4096);
            builder.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
            for (Pulse pulse : PULSES) {
                float age = pulse.age + event.getPartialTick();
                float fade = fade(pulse, age);
                addRing(builder, poseStack.last(), pulse.origin, age, pulse.durationTicks, fade);
                for (SonarPulsePacket.Echo echo : pulse.echoes) {
                    addEcho(builder, poseStack.last(), camera, echo, fade);
                }
            }
            ECHO_RENDER_TYPE.end(builder, 0, 0, 0);
        } finally {
            poseStack.popPose();
        }
    }

    private static float fade(Pulse pulse, float age) {
        return Math.max(0.0F, Math.min(1.0F, (pulse.durationTicks - age) / 10.0F));
    }

    private static double ringRadius(float age, int durationTicks) {
        return 0.5D + (MAX_RING_RADIUS - 0.5D)
                * Math.max(0.0F, Math.min(1.0F, age / durationTicks));
    }

    private static void spawnRingParticles(Minecraft minecraft, Pulse pulse) {
        double radius = ringRadius(pulse.age, pulse.durationTicks);
        double y = pulse.origin.y + 0.08D;
        for (int i = 0; i < 32; i++) {
            double angle = Math.PI * 2.0D * i / 32.0D + pulse.age * 0.035D;
            minecraft.level.addParticle(RING_DUST,
                    pulse.origin.x + Math.cos(angle) * radius, y,
                    pulse.origin.z + Math.sin(angle) * radius,
                    0.0D, 0.018D, 0.0D);
        }
    }

    private static void addRing(BufferBuilder builder, PoseStack.Pose pose, Vec3 origin,
                                float age, int durationTicks, float fade) {
        double radius = ringRadius(age, durationTicks);
        double y = origin.y + 0.08D;
        int segments = 64;
        for (int i = 0; i < segments; i++) {
            double a0 = Math.PI * 2.0D * i / segments;
            double a1 = Math.PI * 2.0D * (i + 1) / segments;
            double inner = Math.max(0.0D, radius - 0.055D);
            double outer = radius + 0.055D;
            Vec3 p0 = new Vec3(origin.x + Math.cos(a0) * inner, y, origin.z + Math.sin(a0) * inner);
            Vec3 p1 = new Vec3(origin.x + Math.cos(a0) * outer, y, origin.z + Math.sin(a0) * outer);
            Vec3 p2 = new Vec3(origin.x + Math.cos(a1) * outer, y, origin.z + Math.sin(a1) * outer);
            Vec3 p3 = new Vec3(origin.x + Math.cos(a1) * inner, y, origin.z + Math.sin(a1) * inner);
            addQuad(builder, pose, p0, p1, p2, p3,
                    0.10F, 0.78F, 1.0F, 0.42F * fade);
        }
    }

    private static void addEcho(BufferBuilder builder, PoseStack.Pose pose, Vec3 camera,
                                SonarPulsePacket.Echo echo, float fade) {
        Vec3 center = new Vec3(echo.x, echo.y, echo.z);
        Vec3 right = horizontalRight(camera, center);
        float red = echo.corrupted ? 1.0F : 0.12F;
        float green = echo.corrupted ? 0.12F : 0.82F;
        float blue = echo.corrupted ? 0.08F : 1.0F;
        addDiamond(builder, pose, center, right, 0.34D,
                red, green, blue, 0.88F * fade);
        addDiamond(builder, pose, center.add(0.0D, -0.52D, 0.0D), right, 0.13D,
                red, green, blue, 0.62F * fade);
        addDiamond(builder, pose, center, right, 0.15D,
                1.0F, 1.0F, 1.0F, 0.72F * fade);
    }

    private static Vec3 horizontalRight(Vec3 camera, Vec3 center) {
        double dx = camera.x - center.x;
        double dz = camera.z - center.z;
        double length = Math.hypot(dx, dz);
        return length < 1.0E-6D ? new Vec3(1.0D, 0.0D, 0.0D)
                : new Vec3(-dz / length, 0.0D, dx / length);
    }

    private static void addDiamond(BufferBuilder builder, PoseStack.Pose pose, Vec3 center,
                                   Vec3 right, double size, float red, float green, float blue,
                                   float alpha) {
        Vec3 top = center.add(0.0D, size, 0.0D);
        Vec3 rightPoint = center.add(right.scale(size));
        Vec3 bottom = center.add(0.0D, -size, 0.0D);
        Vec3 left = center.add(right.scale(-size));
        addQuad(builder, pose, top, rightPoint, bottom, left, red, green, blue, alpha);
    }

    private static void addQuad(BufferBuilder builder, PoseStack.Pose pose,
                                Vec3 p0, Vec3 p1, Vec3 p2, Vec3 p3,
                                float red, float green, float blue, float alpha) {
        builder.vertex(pose.pose(), (float) p0.x, (float) p0.y, (float) p0.z)
                .color(red, green, blue, alpha).endVertex();
        builder.vertex(pose.pose(), (float) p1.x, (float) p1.y, (float) p1.z)
                .color(red, green, blue, alpha).endVertex();
        builder.vertex(pose.pose(), (float) p2.x, (float) p2.y, (float) p2.z)
                .color(red, green, blue, alpha).endVertex();
        builder.vertex(pose.pose(), (float) p3.x, (float) p3.y, (float) p3.z)
                .color(red, green, blue, alpha).endVertex();
    }

    private static final class Pulse {
        private final Vec3 origin;
        private final List<SonarPulsePacket.Echo> echoes;
        private final int durationTicks;
        private int age;

        private Pulse(SonarPulsePacket packet) {
            this.origin = packet.getOrigin();
            this.echoes = packet.getEchoes();
            this.durationTicks = packet.getDurationTicks();
        }
    }
}
