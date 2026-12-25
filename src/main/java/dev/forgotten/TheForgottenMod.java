package dev.forgotten;

import dev.forgotten.command.ForgottenCommand;
import dev.forgotten.config.ForgottenConfig;
import dev.forgotten.director.HorrorDirector;
import dev.forgotten.net.EffectPayload;
import dev.forgotten.registry.ModEntities;
import dev.forgotten.registry.ModSounds;
import net.fabricmc.api.ModInitializer;
import net.minecraft.util.Identifier;

public class TheForgottenMod implements ModInitializer {
    public static final String ID = "theforgotten";

    public static Identifier id(String path) { return Identifier.of(ID, path); }

    @Override
    public void onInitialize() {
        ForgottenConfig.load();
        ModSounds.register();
        ModEntities.register();
        EffectPayload.register();
        HorrorDirector.register();
        ForgottenCommand.register();
    }
}
