package dev.azoolotl.godforged.entity;

import dev.azoolotl.godforged.GodForged;
import dev.azoolotl.godforged.entity.boss.ForgemasterEntity;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;

public final class ModEntities {
    public static final RegistryKey<EntityType<?>> FORGEMASTER_KEY =
            RegistryKey.of(RegistryKeys.ENTITY_TYPE, GodForged.id("forgemaster"));

    public static final EntityType<ForgemasterEntity> FORGEMASTER = Registry.register(Registries.ENTITY_TYPE, FORGEMASTER_KEY,
            EntityType.Builder.create(ForgemasterEntity::new, SpawnGroup.MONSTER)
                    .dimensions(1.4f, 3.0f)
                    .maxTrackingRange(16)
                    .makeFireImmune()
                    .build(FORGEMASTER_KEY));

    private ModEntities() {}

    public static void register() {
        FabricDefaultAttributeRegistry.register(FORGEMASTER, ForgemasterEntity.createAttributes());
    }
}
