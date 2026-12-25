package dev.forgotten.director;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import dev.forgotten.brain.Action;
import dev.forgotten.brain.Brain;
import dev.forgotten.brain.PlayerProfile;
import dev.forgotten.brain.Situation;
import dev.forgotten.config.ForgottenConfig;
import dev.forgotten.entity.ForgottenEntity;
import dev.forgotten.net.EffectPayload;
import dev.forgotten.registry.ModEntities;
import dev.forgotten.registry.ModSounds;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.registry.tag.BiomeTags;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.WorldSavePath;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.random.RandomGenerator;

/** Server-side authority. Owns every profile and every body, so clients can never disagree. */
public final class HorrorDirector {
    private static final Gson GSON = new Gson();
    private static final Map<UUID, PlayerProfile> PROFILES = new HashMap<>();
    private static final Map<UUID, ForgottenEntity> BODIES = new HashMap<>();
    private static final List<Task> TASKS = new ArrayList<>();
    private static final RandomGenerator RANDOM = new java.util.Random();
    private static long ticks;

    private record Task(long due, Runnable run) {}

    private HorrorDirector() {}

    public static void register() {
        ServerLifecycleEvents.SERVER_STARTED.register(HorrorDirector::load);
        ServerLifecycleEvents.SERVER_STOPPING.register(HorrorDirector::save);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            PROFILES.clear();
            BODIES.clear();
            TASKS.clear();
        });
        ServerTickEvents.END_SERVER_TICK.register(HorrorDirector::tick);
    }

    public static PlayerProfile profile(UUID id) { return PROFILES.computeIfAbsent(id, k -> new PlayerProfile()); }

    public static void later(int delay, Runnable run) { TASKS.add(new Task(ticks + delay, run)); }

    private static void tick(MinecraftServer server) {
        ticks++;
        if (!TASKS.isEmpty()) {
            List<Task> due = TASKS.stream().filter(t -> t.due() <= ticks).toList();
            TASKS.removeAll(due);
            due.forEach(t -> t.run().run());
        }
        BODIES.values().removeIf(e -> e.isRemoved());
        if (!ForgottenConfig.get().enabled) return;
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            // Spread players over the second to avoid load spikes.
            if ((ticks + Math.floorMod(player.getUuid().hashCode(), 20)) % 20 != 0) continue;
            if (!eligible(player)) continue;
            PlayerProfile profile = profile(player.getUuid());
            Situation situation = observe(player);
            profile.remember(cell(player), situation.indoors());
            Action action = Brain.think(profile, situation, ForgottenConfig.get().tuning(), RANDOM);
            if (action != Action.NONE) perform(player, action);
        }
        if (ticks % 6000 == 0) save(server);
    }

    public static boolean eligible(ServerPlayerEntity p) {
        return p.isAlive() && !p.isCreative() && !p.isSpectator() && !p.isSleeping();
    }

    private static String cell(ServerPlayerEntity p) {
        return p.getServerWorld().getRegistryKey().getValue() + ":" + (p.getBlockPos().getX() >> 4)
                + ":" + (p.getBlockPos().getZ() >> 4);
    }

    private static Situation observe(ServerPlayerEntity player) {
        ServerWorld world = player.getServerWorld();
        BlockPos pos = player.getBlockPos();
        var biome = world.getBiome(pos);
        boolean indoors = Senses.indoors(world, pos);
        int companions = world.getPlayers(o -> o != player && o.isAlive() && !o.isSpectator()
                && o.squaredDistanceTo(player) < 32 * 32).size();
        return new Situation(world.isNight(), biome.isIn(BiomeTags.IS_FOREST) || biome.isIn(BiomeTags.IS_TAIGA),
                indoors && pos.getY() < world.getSeaLevel() - 8, indoors, player.isSprinting(),
                companions, world.getLightLevel(pos));
    }

    public static boolean perform(ServerPlayerEntity player, Action action) {
        ForgottenConfig config = ForgottenConfig.get();
        var random = player.getServerWorld().getRandom();
        double behind = 110 + random.nextInt(140);
        switch (action) {
            case WATCH -> {
                return spawn(player, ForgottenEntity.Mode.WATCH, 34, 64, 15, 55, true, false, 0);
            }
            case STALK -> {
                // It knows where the player usually goes back to, and waits on that way.
                Double home = angleHome(player);
                if (home != null && spawn(player, ForgottenEntity.Mode.STALK, 24, 40,
                        Math.max(0, Math.abs(home) - 20), Math.abs(home) + 20, true, true, Math.signum(home))) return true;
                return spawn(player, ForgottenEntity.Mode.STALK, 24, 40, 100, 180, true, true, 0);
            }
            case HUNT -> {
                Manipulator.sound(player, ModSounds.SCREAM, Manipulator.around(player, 30, behind), 3.0f, 1.0f);
                // A warning and a few seconds to react before anything appears.
                later(120, () -> {
                    if (!eligible(player) || player.isDisconnected()) return;
                    if (spawn(player, ForgottenEntity.Mode.HUNT, 24, 36, 110, 180, false, true, 0)
                            && config.allowDarknessEffect) {
                        player.addStatusEffect(new StatusEffectInstance(StatusEffects.DARKNESS, 160, 0, true, false));
                    }
                });
            }
            case BRANCH -> Manipulator.sound(player, ModSounds.BRANCH,
                    Manipulator.around(player, 8 + random.nextInt(14), behind), 1.2f, 0.85f + random.nextFloat() * 0.3f);
            case DISTANT_STEPS -> {
                // Steps that come closer and then simply stop.
                for (int i = 0; i < 6; i++) {
                    Vec3d at = Manipulator.around(player, 18 - i * 1.7, behind);
                    later(i * 13, () -> Manipulator.sound(player, ModSounds.STEP_SOFT, at, 1.3f, 0.9f));
                }
            }
            case BREATH -> {
                Manipulator.sound(player, ModSounds.BREATH, Manipulator.around(player, 3.5, 180), 0.55f, 1.0f);
                EffectPayload.send(player, EffectPayload.DREAD, 0.5f, 80);
            }
            case WHISPER -> Manipulator.sound(player, ModSounds.WHISPER,
                    Manipulator.around(player, 4, random.nextBoolean() ? 100 : -100), 0.6f, 1.0f);
            case SCREAM -> Manipulator.sound(player, ModSounds.SCREAM,
                    Manipulator.around(player, 45, random.nextInt(360)), 4.0f, 0.9f + random.nextFloat() * 0.15f);
            case MIMIC -> Manipulator.mimic(player);
            case DOOR -> {
                if (!config.manipulateDoorsAndFire) return false;
                return Manipulator.door(player);
            }
            case FLICKER -> {
                List<BlockPos> lights = Manipulator.lights(player);
                if (lights.isEmpty()) return config.manipulateDoorsAndFire && Manipulator.snuff(player);
                int[] pattern = {0, 3, 7, 9, 22, 45};
                for (int i = 0; i < pattern.length; i++) {
                    boolean lit = i % 2 == 1;
                    later(pattern[i] + 1, () -> Manipulator.showLights(player, lights, lit));
                }
            }
            case PHANTOM -> Manipulator.phantom(player);
            case NONE -> {}
        }
        return true;
    }

    /** Direction to the remembered home relative to the view, or null if unknown or already close. */
    private static Double angleHome(ServerPlayerEntity player) {
        String home = profile(player.getUuid()).home();
        String here = player.getServerWorld().getRegistryKey().getValue() + ":";
        if (home == null || !home.startsWith(here)) return null;
        String[] cell = home.substring(here.length()).split(":");
        double dx = Integer.parseInt(cell[0]) * 16 + 8 - player.getX();
        double dz = Integer.parseInt(cell[1]) * 16 + 8 - player.getZ();
        if (dx * dx + dz * dz < 48 * 48) return null;
        double yaw = Math.toDegrees(Math.atan2(-dx, dz)) - player.getYaw();
        return ((yaw % 360) + 540) % 360 - 180;
    }

    private static boolean spawn(ServerPlayerEntity player, ForgottenEntity.Mode mode, double min, double max,
                                 double minAngle, double maxAngle, boolean cover, boolean hidden, double side) {
        ForgottenEntity old = BODIES.get(player.getUuid());
        if (old != null && !old.isRemoved()) return false;
        if (BODIES.size() >= ForgottenConfig.get().maxBodies) return false;
        ServerWorld world = player.getServerWorld();
        // Players who are close together share one creature.
        for (ForgottenEntity other : BODIES.values()) {
            if (other.getEntityWorld() == world && other.squaredDistanceTo(player) < 96 * 96) return false;
        }
        BlockPos pos = SpotFinder.find(player, min, max, minAngle, maxAngle, cover, hidden, side);
        if (pos == null) return false;
        ForgottenEntity entity = ModEntities.FORGOTTEN.create(world, SpawnReason.EVENT);
        if (entity == null) return false;
        float yaw = (float) Math.toDegrees(Math.atan2(player.getZ() - pos.getZ(), player.getX() - pos.getX())) - 90;
        entity.refreshPositionAndAngles(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0);
        entity.haunt(player.getUuid(), mode);
        if (!world.spawnEntity(entity)) return false;
        BODIES.put(player.getUuid(), entity);
        return true;
    }

    public static void dismiss(UUID player) {
        ForgottenEntity entity = BODIES.remove(player);
        if (entity != null) entity.discard();
    }

    private static Path file(MinecraftServer server) {
        return server.getSavePath(WorldSavePath.ROOT).resolve("theforgotten_profiles.json");
    }

    private static void load(MinecraftServer server) {
        PROFILES.clear();
        try {
            if (Files.exists(file(server))) {
                Map<UUID, PlayerProfile> read = GSON.fromJson(Files.readString(file(server)),
                        new TypeToken<Map<UUID, PlayerProfile>>() {}.getType());
                if (read != null) PROFILES.putAll(read);
            }
        } catch (IOException | RuntimeException e) {
            System.err.println("[theforgotten] could not read profiles: " + e.getMessage());
        }
    }

    private static void save(MinecraftServer server) {
        try {
            Files.writeString(file(server), GSON.toJson(PROFILES, new TypeToken<Map<UUID, PlayerProfile>>() {}.getType()));
        } catch (IOException e) {
            System.err.println("[theforgotten] could not save profiles: " + e.getMessage());
        }
    }
}
