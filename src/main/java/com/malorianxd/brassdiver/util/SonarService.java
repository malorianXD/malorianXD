package com.malorianxd.brassdiver.util;

import com.malorianxd.brassdiver.entity.BrassDiverEntity;
import com.malorianxd.brassdiver.entity.CorruptedBrassDiverEntity;
import com.malorianxd.brassdiver.network.ModNetwork;
import com.malorianxd.brassdiver.network.SonarPulsePacket;
import com.malorianxd.brassdiver.registry.ModSounds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Server-authoritative cooldown, fixed all-entity echo snapshot and acoustic alert. */
public final class SonarService {
    public static final double DETECTION_RADIUS = 32.0D;
    public static final double HEARING_RADIUS = 48.0D;
    public static final int COOLDOWN_TICKS = 100;

    private SonarService() {
    }

    public enum PingResult {
        SUCCESS,
        COOLDOWN
    }

    /** The handheld sonar has its own power supply; diving equipment is optional. */
    public static PingResult check(Player player, ItemStack sonar) {
        return player.getCooldowns().isOnCooldown(sonar.getItem())
                ? PingResult.COOLDOWN : PingResult.SUCCESS;
    }

    public static PingResult ping(ServerPlayer player, ItemStack sonar) {
        PingResult checked = check(player, sonar);
        if (checked != PingResult.SUCCESS) {
            return checked;
        }
        ServerLevel level = player.getLevel();
        player.getCooldowns().addCooldown(sonar.getItem(), COOLDOWN_TICKS);
        Vec3 origin = player.position().add(0.0D, 0.35D, 0.0D);
        List<SonarPulsePacket.Echo> echoes = collectEchoes(level, origin, player);
        alertEnemies(level, origin, player);
        ModNetwork.sendToPlayer(player, new SonarPulsePacket(
                origin, echoes, SonarPulsePacket.ECHO_DURATION_TICKS));
        level.playSound(null, player.blockPosition(), ModSounds.SONAR_PING.get(),
                SoundSource.PLAYERS, 1.8F, 1.0F);
        level.sendParticles(ParticleTypes.END_ROD,
                origin.x, origin.y, origin.z, 18,
                0.35D, 0.15D, 0.35D, 0.04D);
        return PingResult.SUCCESS;
    }

    /**
     * Returns fixed positions for every nearby entity type, deliberately without
     * entity IDs or continuing tracking data. The two-argument overload is kept
     * for callers that want an unfiltered snapshot; normal pings exclude their owner.
     */
    public static List<SonarPulsePacket.Echo> collectEchoes(ServerLevel level, Vec3 origin) {
        return collectEchoes(level, origin, null);
    }

    public static List<SonarPulsePacket.Echo> collectEchoes(ServerLevel level, Vec3 origin,
                                                              @Nullable Entity source) {
        double radius = DETECTION_RADIUS;
        AABB area = new AABB(
                origin.x - radius, origin.y - radius, origin.z - radius,
                origin.x + radius, origin.y + radius, origin.z + radius);
        List<SonarPulsePacket.Echo> echoes = new ArrayList<>();
        for (Entity entity : level.getEntitiesOfClass(Entity.class, area)) {
            if (entity == source || !entity.isAlive()
                    || entity.distanceToSqr(origin.x, origin.y, origin.z) > radius * radius
                    || (entity instanceof BrassDiverEntity diver && diver.isPostKillDespawning())) {
                continue;
            }
            echoes.add(new SonarPulsePacket.Echo(
                    entity.getX(), entity.getY() + entity.getBbHeight() * 0.55D, entity.getZ(),
                    entity instanceof CorruptedBrassDiverEntity));
        }
        echoes.sort(Comparator.comparingDouble(echo -> {
            double dx = echo.x - origin.x;
            double dy = echo.y - origin.y;
            double dz = echo.z - origin.z;
            return dx * dx + dy * dy + dz * dz;
        }));
        if (echoes.size() > SonarPulsePacket.MAX_ECHOES) {
            return List.copyOf(echoes.subList(0, SonarPulsePacket.MAX_ECHOES));
        }
        return List.copyOf(echoes);
    }

    private static void alertEnemies(ServerLevel level, Vec3 origin, Player source) {
        double radius = HEARING_RADIUS;
        AABB area = new AABB(
                origin.x - radius, origin.y - radius, origin.z - radius,
                origin.x + radius, origin.y + radius, origin.z + radius);
        for (BrassDiverEntity diver : level.getEntitiesOfClass(BrassDiverEntity.class, area)) {
            if (diver.distanceToSqr(origin.x, origin.y, origin.z) <= radius * radius) {
                // This path intentionally ignores walls and the ordinary noise cooldown.
                diver.hearSonar(origin, source);
            }
        }
    }
}
