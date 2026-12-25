package dev.forgotten.net;

import dev.forgotten.TheForgottenMod;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.server.network.ServerPlayerEntity;

public record EffectPayload(int kind, float strength, int ticks) implements CustomPayload {
    public static final int DREAD = 0, SHAKE = 1, PHANTOM = 2;

    public static final CustomPayload.Id<EffectPayload> ID = new CustomPayload.Id<>(TheForgottenMod.id("effect"));
    public static final PacketCodec<RegistryByteBuf, EffectPayload> CODEC = PacketCodec.tuple(
            PacketCodecs.VAR_INT, EffectPayload::kind,
            PacketCodecs.FLOAT, EffectPayload::strength,
            PacketCodecs.VAR_INT, EffectPayload::ticks,
            EffectPayload::new);

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() { return ID; }

    public static void register() { PayloadTypeRegistry.playS2C().register(ID, CODEC); }

    public static void send(ServerPlayerEntity player, int kind, float strength, int ticks) {
        if (ServerPlayNetworking.canSend(player, ID)) {
            ServerPlayNetworking.send(player, new EffectPayload(kind, strength, ticks));
        }
    }
}
