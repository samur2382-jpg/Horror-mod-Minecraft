package dev.forgotten.registry;

import dev.forgotten.TheForgottenMod;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

public final class ModSounds {
    public static final SoundEvent BREATH = of("breath");
    public static final SoundEvent STEP_SOFT = of("step_soft");
    public static final SoundEvent STEP_HARD = of("step_hard");
    public static final SoundEvent STEP_WOOD = of("step_wood");
    public static final SoundEvent RUN = of("run");
    public static final SoundEvent BRANCH = of("branch");
    public static final SoundEvent SCREAM = of("scream_far");
    public static final SoundEvent WHISPER = of("whisper");
    public static final SoundEvent OBSERVE = of("observe");
    public static final SoundEvent VANISH = of("vanish");
    public static final SoundEvent ATTACK = of("attack");

    private static SoundEvent of(String name) { return SoundEvent.of(TheForgottenMod.id(name)); }

    public static void register() {
        for (SoundEvent s : new SoundEvent[]{BREATH, STEP_SOFT, STEP_HARD, STEP_WOOD, RUN, BRANCH, SCREAM,
                WHISPER, OBSERVE, VANISH, ATTACK}) {
            Identifier id = s.id();
            Registry.register(Registries.SOUND_EVENT, id, s);
        }
    }
}
