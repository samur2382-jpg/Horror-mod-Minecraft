package dev.forgotten.registry;

import dev.forgotten.TheForgottenMod;
import dev.forgotten.entity.ForgottenEntity;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;

public final class ModEntities {
    public static final RegistryKey<EntityType<?>> KEY =
            RegistryKey.of(RegistryKeys.ENTITY_TYPE, TheForgottenMod.id("forgotten"));

    public static final EntityType<ForgottenEntity> FORGOTTEN = EntityType.Builder
            .create(ForgottenEntity::new, SpawnGroup.MONSTER)
            .dimensions(0.7f, 3.15f)
            .eyeHeight(2.95f)
            .maxTrackingRange(10)
            .trackingTickInterval(2)
            .disableSaving() // never stored in chunks, so it can never pile up as duplicates
            .build(KEY);

    public static void register() {
        Registry.register(Registries.ENTITY_TYPE, KEY, FORGOTTEN);
        FabricDefaultAttributeRegistry.register(FORGOTTEN, ForgottenEntity.createAttributes());
    }
}
