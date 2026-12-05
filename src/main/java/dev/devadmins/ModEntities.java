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
	/** One entity type per look. Same behaviour, different skin; the look follows how far the player has got. */
	public static final EntityType<AdministrationEntity> ADMINISTRATION = reg("administration", AdministrationEntity::new);
	public static final EntityType<AdministrationEntity> ADMINISTRATION_1 = reg("administration_1", AdministrationEntity::new);
	public static final EntityType<AdministrationEntity> ADMINISTRATION_2 = reg("administration_2", AdministrationEntity::new);
	public static final EntityType<AdministrationEntity> ADMINISTRATION_3 = reg("administration_3", AdministrationEntity::new);

	public static EntityType<AdministrationEntity> forStage(int stage) {
		return switch (Math.max(0, Math.min(3, stage))) {
			case 0 -> ADMINISTRATION;
			case 1 -> ADMINISTRATION_1;
			case 2 -> ADMINISTRATION_2;
			default -> ADMINISTRATION_3;
		};
	}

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
		FabricDefaultAttributeRegistry.register(ADMINISTRATION_1, AdminEntity.attributes());
		FabricDefaultAttributeRegistry.register(ADMINISTRATION_2, AdminEntity.attributes());
		FabricDefaultAttributeRegistry.register(ADMINISTRATION_3, AdminEntity.attributes());
	}

	private ModEntities() {
	}
}
