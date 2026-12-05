package dev.devadmins;

import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Identifier;

public final class ModEntities {
	public static final EntityType<AdministrationEntity> ADMINISTRATION = reg("administration", AdministrationEntity::new);
	public static final EntityType<DevEntity> DEV = reg("dev", DevEntity::new);

	private static <T extends AdminEntity> EntityType<T> reg(String name, EntityType.EntityFactory<T> factory) {
		Identifier id = Identifier.of(DevAdmins.MOD_ID, name);
		RegistryKey<EntityType<?>> key = RegistryKey.of(RegistryKeys.ENTITY_TYPE, id);
		EntityType<T> type = EntityType.Builder.create(factory, SpawnGroup.MONSTER)
			.dimensions(0.6f, 1.8f)
			.maxTrackingRange(10)
			.build(key);
		return Registry.register(Registries.ENTITY_TYPE, key, type);
	}

	public static void init() {
		FabricDefaultAttributeRegistry.register(ADMINISTRATION, AdminEntity.attributes());
		FabricDefaultAttributeRegistry.register(DEV, AdminEntity.attributes());
	}

	private ModEntities() {
	}
}
