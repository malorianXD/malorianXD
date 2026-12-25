package com.malorianxd.brassdiver;

import com.malorianxd.brassdiver.util.DivingArmorService;
import com.malorianxd.brassdiver.util.DivingSpotlight;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Forge-bus entry points; all gameplay mutations remain on the server. */
@Mod.EventBusSubscriber(modid = BrassDiverMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class DivingArmorEvents {
    private DivingArmorEvents() {
    }

    @SubscribeEvent
    public static void beforeLivingTick(LivingEvent.LivingTickEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            DivingArmorService.beforeLivingTick(player);
        }
    }

    @SubscribeEvent
    public static void afterPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.player instanceof ServerPlayer player) {
            DivingArmorService.afterPlayerTick(player);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDamage(LivingDamageEvent event) {
        if (!event.isCanceled() && event.getEntity() instanceof ServerPlayer player) {
            DivingArmorService.consumeDamageAir(player, event.getAmount());
        }
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            DivingArmorService.clearPlayer(player);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            DivingArmorService.clearPlayer(player);
        }
    }

    @SubscribeEvent
    public static void onDimensionChange(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            DivingArmorService.clearPlayer(player);
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        DivingSpotlight.clearAll();
    }
}
