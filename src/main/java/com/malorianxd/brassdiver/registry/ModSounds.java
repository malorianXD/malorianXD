package com.malorianxd.brassdiver.registry;

import com.malorianxd.brassdiver.BrassDiverMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, BrassDiverMod.MOD_ID);

    public static final RegistryObject<SoundEvent> AMBIENT = register("brass_diver.ambient");
    public static final RegistryObject<SoundEvent> IDLE_BREATH = register("brass_diver.idle_breath");
    public static final RegistryObject<SoundEvent> POST_KILL_EXHALE = register("brass_diver.post_kill_exhale");
    public static final RegistryObject<SoundEvent> HEAVY_STEP = register("brass_diver.heavy_step");
    public static final RegistryObject<SoundEvent> NOISE = register("brass_diver.noise");
    public static final RegistryObject<SoundEvent> HURT = register("brass_diver.hurt");
    public static final RegistryObject<SoundEvent> DEATH = register("brass_diver.death");
    public static final RegistryObject<SoundEvent> STEP = register("brass_diver.step");
    public static final RegistryObject<SoundEvent> CRUSH = register("brass_diver.attack_crush");
    public static final RegistryObject<SoundEvent> HARPOON = register("brass_diver.attack_harpoon");
    public static final RegistryObject<SoundEvent> BURST = register("brass_diver.attack_burst");
    public static final RegistryObject<SoundEvent> HARPOON_HIT = register("brass_diver.harpoon_hit");
    public static final RegistryObject<SoundEvent> CHAIN_STRAIN = register("brass_diver.chain_strain");
    public static final RegistryObject<SoundEvent> VALVE = register("brass_diver.valve");
    public static final RegistryObject<SoundEvent> SONAR_PING = register("sonar_ping");
    public static final RegistryObject<SoundEvent> CORRUPTED_AMBIENT = register("corrupted_ambient");
    public static final RegistryObject<SoundEvent> CORRUPTED_STEP = register("corrupted_step");
    public static final RegistryObject<SoundEvent> CORRUPTED_HURT = register("corrupted_hurt");
    public static final RegistryObject<SoundEvent> CORRUPTED_DEATH = register("corrupted_death");
    public static final RegistryObject<SoundEvent> CORRUPTED_SLAM = register("corrupted_slam");
    public static final RegistryObject<SoundEvent> OLD_MAN_AMBIENT = register("spring_loaded_old_man.tick_ambient");
    public static final RegistryObject<SoundEvent> OLD_MAN_RATCHET = register("spring_loaded_old_man.ratchet_windup");
    public static final RegistryObject<SoundEvent> OLD_MAN_SPRING_RELEASE = register("spring_loaded_old_man.spring_release");
    public static final RegistryObject<SoundEvent> OLD_MAN_SCRAPE = register("spring_loaded_old_man.metal_scrape_crawl");
    public static final RegistryObject<SoundEvent> OLD_MAN_STEP = register("spring_loaded_old_man.step_heavy");
    public static final RegistryObject<SoundEvent> OLD_MAN_HURT = register("spring_loaded_old_man.hurt");
    public static final RegistryObject<SoundEvent> OLD_MAN_DEATH = register("spring_loaded_old_man.death");

    private static RegistryObject<SoundEvent> register(String name) {
        return SOUNDS.register(name, () -> new SoundEvent(
                new ResourceLocation(BrassDiverMod.MOD_ID, name)
        ));
    }

    private ModSounds() {
    }
}
