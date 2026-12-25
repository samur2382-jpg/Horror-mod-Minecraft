package dev.forgotten.client;

import dev.forgotten.TheForgottenMod;
import dev.forgotten.net.EffectPayload;
import dev.forgotten.registry.ModEntities;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.render.entity.model.EntityModelLayer;

public class TheForgottenClient implements ClientModInitializer {
    public static final EntityModelLayer LAYER = new EntityModelLayer(TheForgottenMod.id("forgotten"), "main");

    @Override
    public void onInitializeClient() {
        EntityModelLayerRegistry.registerModelLayer(LAYER, ForgottenModel::getTexturedModelData);
        EntityRendererRegistry.register(ModEntities.FORGOTTEN, ForgottenRenderer::new);
        ClientPlayNetworking.registerGlobalReceiver(EffectPayload.ID,
                (payload, context) -> ClientEffects.start(payload));
        ClientTickEvents.END_CLIENT_TICK.register(ClientEffects::tick);
        HudElementRegistry.addLast(TheForgottenMod.id("dread"), (context, counter) -> ClientEffects.render(context));
    }
}
