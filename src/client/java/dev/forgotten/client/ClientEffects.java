package dev.forgotten.client;

import dev.forgotten.net.EffectPayload;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.math.Vec3d;

public final class ClientEffects {
    private static int dread, dreadTotal, shake, phantom;
    private static float dreadStrength, shakeStrength, jitter;
    private static Vec3d phantomAt;

    private ClientEffects() {}

    public static void start(EffectPayload effect) {
        switch (effect.kind()) {
            case EffectPayload.DREAD -> {
                dread = dreadTotal = Math.max(1, effect.ticks());
                dreadStrength = effect.strength();
            }
            case EffectPayload.SHAKE -> {
                shake = effect.ticks();
                shakeStrength = effect.strength();
            }
            case EffectPayload.PHANTOM -> startPhantom(effect.ticks());
            default -> {}
        }
    }

    /** Two pale points at the edge of vision that exist for a moment and for nobody else. */
    private static void startPhantom(int ticks) {
        var player = MinecraftClient.getInstance().player;
        if (player == null) return;
        double yaw = Math.toRadians(player.getYaw() + (player.getRandom().nextBoolean() ? 38 : -38));
        phantomAt = new Vec3d(player.getX() - Math.sin(yaw) * 14, player.getY() + 2.9,
                player.getZ() + Math.cos(yaw) * 14);
        phantom = ticks;
    }

    public static void tick(MinecraftClient client) {
        if (client.player == null || client.world == null) {
            dread = shake = phantom = 0;
            return;
        }
        if (client.isPaused()) return;
        if (dread > 0) dread--;
        if (shake > 0) {
            shake--;
            // Each offset undoes the previous one, so the aim does not drift.
            float next = shake == 0 ? 0 : (client.player.getRandom().nextFloat() - 0.5f) * 3f * shakeStrength * shake / 25f;
            client.player.setPitch(client.player.getPitch() + next - jitter);
            jitter = next;
        }
        if (phantom > 0 && phantom-- % 4 == 0) {
            Vec3d toPlayer = client.player.getEyePos().subtract(phantomAt);
            Vec3d side = new Vec3d(-toPlayer.z, 0, toPlayer.x).normalize().multiply(0.12);
            client.world.addParticleClient(ParticleTypes.WHITE_ASH, phantomAt.x + side.x, phantomAt.y, phantomAt.z + side.z, 0, 0, 0);
            client.world.addParticleClient(ParticleTypes.END_ROD, phantomAt.x + side.x, phantomAt.y, phantomAt.z + side.z, 0, 0, 0);
            client.world.addParticleClient(ParticleTypes.END_ROD, phantomAt.x - side.x, phantomAt.y, phantomAt.z - side.z, 0, 0, 0);
        }
    }

    public static void render(DrawContext context) {
        if (dread <= 0) return;
        float fade = (float) Math.sin(Math.PI * dread / dreadTotal);
        int alpha = (int) (170 * dreadStrength * fade) << 24;
        int w = context.getScaledWindowWidth();
        int h = context.getScaledWindowHeight();
        context.fillGradient(0, 0, w, h / 3, alpha, 0);
        context.fillGradient(0, h - h / 3, w, h, 0, alpha);
    }
}
