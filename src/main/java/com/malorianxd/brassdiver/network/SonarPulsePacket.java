package com.malorianxd.brassdiver.network;

import com.malorianxd.brassdiver.client.SonarClientPulse;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** A single fixed all-entity sonar snapshot; it is not a continuing entity tracker. */
public final class SonarPulsePacket {
    public static final int MAX_ECHOES = 64;
    public static final int ECHO_DURATION_TICKS = 40;

    private final Vec3 origin;
    private final List<Echo> echoes;
    private final int durationTicks;

    public SonarPulsePacket(Vec3 origin, List<Echo> echoes, int durationTicks) {
        this.origin = origin;
        this.echoes = List.copyOf(echoes);
        this.durationTicks = durationTicks;
    }

    public SonarPulsePacket(FriendlyByteBuf buffer) {
        this.origin = new Vec3(buffer.readDouble(), buffer.readDouble(), buffer.readDouble());
        this.durationTicks = buffer.readVarInt();
        int count = buffer.readVarInt();
        if (this.durationTicks <= 0 || this.durationTicks > ECHO_DURATION_TICKS
                || count < 0 || count > MAX_ECHOES) {
            throw new IllegalArgumentException("Invalid sonar pulse packet");
        }
        List<Echo> decoded = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            decoded.add(new Echo(buffer.readDouble(), buffer.readDouble(), buffer.readDouble(),
                    buffer.readBoolean()));
        }
        this.echoes = List.copyOf(decoded);
    }

    public void encode(FriendlyByteBuf buffer) {
        buffer.writeDouble(this.origin.x);
        buffer.writeDouble(this.origin.y);
        buffer.writeDouble(this.origin.z);
        buffer.writeVarInt(this.durationTicks);
        buffer.writeVarInt(this.echoes.size());
        for (Echo echo : this.echoes) {
            buffer.writeDouble(echo.x);
            buffer.writeDouble(echo.y);
            buffer.writeDouble(echo.z);
            buffer.writeBoolean(echo.corrupted);
        }
    }

    /** consumerMainThread already schedules this on the client thread. */
    public void handle(Supplier<NetworkEvent.Context> contextSupplier) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> SonarClientPulse.receive(this));
    }

    public Vec3 getOrigin() {
        return this.origin;
    }

    public List<Echo> getEchoes() {
        return this.echoes;
    }

    public int getDurationTicks() {
        return this.durationTicks;
    }

    /** Fixed world-space point captured at the instant of the impulse. */
    public static final class Echo {
        public final double x;
        public final double y;
        public final double z;
        public final boolean corrupted;

        public Echo(double x, double y, double z, boolean corrupted) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.corrupted = corrupted;
        }
    }
}
