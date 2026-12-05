package dev.devadmins;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Base class for the two "Steve variants". They never hurt anybody: the point is to be seen out of the
 * corner of the eye, to come closer whenever you are not looking, and to vanish when you stare back.
 */
public abstract class AdminEntity extends PathAwareEntity {
	/** Beyond this distance the nightmare darkness hides the entity, so it can't be "looked at". */
	private static final double VISIBLE_RANGE = 6.5;

	/** A harmless sighting in the normal world: stands far away, never approaches, vanishes when noticed. */
	private boolean glimpse;
	private int lifeTicks;
	private int seenTicks;
	private int unseenTicks;
	private int powerTicks;

	protected AdminEntity(EntityType<? extends PathAwareEntity> type, World world) {
		super(type, world);
		this.setPersistent();
	}

	public abstract boolean isDev();

	public void setGlimpse(boolean glimpse) {
		this.glimpse = glimpse;
	}

	public static DefaultAttributeContainer.Builder attributes() {
		return MobEntity.createMobAttributes()
			.add(EntityAttributes.MAX_HEALTH, 20.0)
			.add(EntityAttributes.MOVEMENT_SPEED, 0.25)
			.add(EntityAttributes.ATTACK_DAMAGE, 0.0);
	}

	@Override
	protected void initGoals() {
		// no AI on purpose, all behaviour is scripted in serverTick
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	public boolean cannotDespawn() {
		return true;
	}

	@Override
	public boolean isInvulnerableTo(ServerWorld world, DamageSource source) {
		return !source.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY);
	}

	@Override
	public void tick() {
		super.tick();
		if (this.getEntityWorld() instanceof ServerWorld sw) {
			serverTick(sw);
		}
	}

	private ServerPlayerEntity nearestPlayer(ServerWorld sw) {
		ServerPlayerEntity best = null;
		double bestD = 72.0 * 72.0;
		for (ServerPlayerEntity p : sw.getPlayers()) {
			if (p.isSpectator()) {
				continue;
			}
			double d = p.squaredDistanceTo(this);
			if (d < bestD) {
				bestD = d;
				best = p;
			}
		}
		return best;
	}

	private void serverTick(ServerWorld sw) {
		lifeTicks++;
		ServerPlayerEntity target = nearestPlayer(sw);
		if (target == null || lifeTicks > 20 * 55) {
			this.discard();
			return;
		}

		double dx = target.getX() - this.getX();
		double dz = target.getZ() - this.getZ();
		double dy = target.getEyeY() - this.getEyeY();
		double flat = Math.sqrt(dx * dx + dz * dz);
		float yaw = (float) (MathHelper.atan2(dz, dx) * 180.0 / Math.PI) - 90.0f;
		float pitch = (float) -(MathHelper.atan2(dy, flat) * 180.0 / Math.PI);
		this.setYaw(yaw);
		this.setBodyYaw(yaw);
		this.setHeadYaw(yaw);
		this.setPitch(pitch);

		boolean looking = flat <= (glimpse ? 48.0 : VISIBLE_RANGE) && isLookedAtBy(target);
		if (looking) {
			seenTicks++;
			unseenTicks = 0;
		} else {
			unseenTicks++;
			seenTicks = Math.max(0, seenTicks - 1);
		}

		if (glimpse) {
			// noticed, approached or simply tired of waiting: gone without a sound
			if (flat < 9.0 || (looking && seenTicks > 12) || lifeTicks > 20 * 25) {
				ServerPlayNetworking.send(target, new Payloads.Glitch(0, 3));
				this.discard();
			}
			return;
		}

		// too close: the scare lands, then it is gone. Nobody gets hurt.
		if (flat <= 3.2) {
			ServerPlayNetworking.send(target, new Payloads.Scare(0));
			ServerPlayNetworking.send(target, new Payloads.Glitch(2, 12));
			this.discard();
			return;
		}

		// stared at it for too long: it blinks out with static
		if (looking && seenTicks > 50) {
			ServerPlayNetworking.send(target, new Payloads.Scare(4));
			ServerPlayNetworking.send(target, new Payloads.Glitch(0, 10));
			this.discard();
			return;
		}

		int step = isDev() ? 55 : 38;
		if (!looking && unseenTicks > 0 && unseenTicks % step == 0) {
			approach(sw, target, flat, isDev() ? 2.0 : 3.0);
		}

		powerTicks++;
		if (!looking && powerTicks % (isDev() ? 150 : 220) == 0) {
			if (isDev()) {
				Nightmare.devPower(sw, target);
			} else {
				Nightmare.adminPower(sw, target);
			}
		}
	}

	private boolean isLookedAtBy(ServerPlayerEntity player) {
		Vec3d look = player.getRotationVec(1.0f).normalize();
		Vec3d to = this.getEyePos().subtract(player.getEyePos()).normalize();
		return look.dotProduct(to) > 0.965 && player.canSee(this);
	}

	private void approach(ServerWorld sw, ServerPlayerEntity target, double flat, double stepLen) {
		if (flat < 0.01) {
			return;
		}
		double nx = this.getX() + (target.getX() - this.getX()) / flat * stepLen;
		double nz = this.getZ() + (target.getZ() - this.getZ()) / flat * stepLen;
		Integer y = Nightmare.findStand(sw, MathHelper.floor(nx), MathHelper.floor(nz), target.getBlockY());
		if (y == null) {
			return;
		}
		this.refreshPositionAndAngles(nx, y, nz, this.getYaw(), this.getPitch());
	}
}
