package dev.forgotten.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.forgotten.brain.Brain;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class ForgottenConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static ForgottenConfig current = new ForgottenConfig();

    public boolean enabled = true;
    public int gracePeriodMinutes = 15;
    public double eventFrequency = 1.0;
    public double menaceGain = 1.0;
    public int huntCooldownMinutes = 40;
    public float attackDamage = 9.0f;
    public boolean manipulateDoorsAndFire = true;
    public boolean allowDarknessEffect = true;
    public int maxBodies = 3;

    public static ForgottenConfig get() { return current; }

    public Brain.Tuning tuning() {
        return new Brain.Tuning(gracePeriodMinutes * 60L, eventFrequency, menaceGain, huntCooldownMinutes * 60L);
    }

    public static void load() {
        Path file = FabricLoader.getInstance().getConfigDir().resolve("theforgotten.json");
        try {
            if (Files.exists(file)) {
                ForgottenConfig read = GSON.fromJson(Files.readString(file), ForgottenConfig.class);
                if (read != null) current = read;
            }
            Files.writeString(file, GSON.toJson(current));
        } catch (IOException | RuntimeException e) {
            System.err.println("[theforgotten] config unreadable, using defaults: " + e.getMessage());
        }
    }
}
