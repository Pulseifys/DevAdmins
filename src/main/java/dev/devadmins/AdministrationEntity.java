package dev.devadmins;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.world.World;

public class AdministrationEntity extends AdminEntity {
	public AdministrationEntity(EntityType<? extends PathAwareEntity> type, World world) {
		super(type, world);
	}

	@Override
	public boolean isDev() {
		return false;
	}
}
