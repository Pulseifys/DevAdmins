package dev.devadmins;

import net.fabricmc.fabric.api.entity.event.v1.EntitySleepEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.HorizontalFacingBlock;
import net.minecraft.block.SignBlock;
import net.minecraft.block.entity.SignBlockEntity;
import net.minecraft.block.entity.SignText;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.network.packet.s2c.play.PositionFlag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.DyeColor;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Server side of the nightmare: the player wakes up in a pitch dark copy of the world, things appear
 * when they are not looked at, and in the end they are thrown back into bed with "Это был сон?".
 * Nobody dies in here, the whole point is to be scared, not killed.
 */
public final class Nightmare {
	// ---- pacing: the mod starts calm, the nightmare is rare and comes late ----
	/** No nightmare before this many nights have been slept through (2 = only after the first night has passed). */
	private static final int MIN_NIGHTS = 2;
	/** Natural nightmares per world and player. Commands are not limited. */
	private static final int MAX_NIGHTMARES = 2;
	/** Nights that have to pass between two nightmares. */
	private static final int GAP_NIGHTS = 10;
	/** If the first nightmare has not happened by this night, it happens. */
	private static final int PITY_NIGHT = 5;
	private static final float FIRST_CHANCE = 0.35f;
	private static final float LATER_CHANCE = 0.20f;

	private static boolean shouldNightmare(Progress.Data d, Random r) {
		if (d.nightmares >= MAX_NIGHTMARES || d.nights < MIN_NIGHTS) {
			return false;
		}
		if (d.nightmares > 0 && d.sinceNightmare < GAP_NIGHTS) {
			return false;
		}
		if (d.nightmares == 0 && d.nights >= PITY_NIGHT) {
			return true;
		}
		return r.nextFloat() < (d.nightmares == 0 ? FIRST_CHANCE : LATER_CHANCE);
	}

	private static final String[][] SIGNS = {
		{"ОН", "СМОТРИТ", "НА ТЕБЯ"},
		{"НЕ", "ОБОРАЧИВАЙСЯ"},
		{"ТЫ УЖЕ", "БЫЛ ЗДЕСЬ"},
		{"Я ЖДУ", "ТЕБЯ"},
		{"ADMIN", "WAS HERE"},
		{"Dev:", "это не баг", "это ты"},
		{"ПРОСНИСЬ", "", "ПРОСНИСЬ"},
		{"ЕГО НЕТ", "В ИГРЕ"},
		{"ЭТО НЕ", "СОН"},
		{"НЕ ИЩИ", "КРОВАТЬ"},
	};

	private static final Map<UUID, State> ACTIVE = new HashMap<>();
	private static final Map<UUID, BlockPos> BEDS = new HashMap<>();
	private static final Map<UUID, Pending> PENDING = new HashMap<>();
	private static final Map<UUID, Integer> EPILOGUE = new HashMap<>();

	private record Pending(int ticks, BlockPos bed) {
	}

	private record Saved(BlockPos pos, BlockState old) {
	}

	private record Msg(int tick, Text text) {
	}

	private static final class State {
		ServerWorld world;
		BlockPos bed;
		int age;
		int total;
		int next;
		final List<Saved> saved = new ArrayList<>();
		final List<AdminEntity> ents = new ArrayList<>();
		final List<Msg> msgs = new ArrayList<>();
	}

	// ------------------------------------------------------------------ setup

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(Nightmare::tick);

		EntitySleepEvents.START_SLEEPING.register((entity, pos) -> {
			if (entity instanceof ServerPlayerEntity p) {
				BEDS.put(p.getUuid(), pos.toImmutable());
			}
		});

		EntitySleepEvents.STOP_SLEEPING.register((entity, pos) -> {
			if (entity instanceof ServerPlayerEntity p && p.getEntityWorld() instanceof ServerWorld w
				&& w.isDay() && !isActive(p) && !PENDING.containsKey(p.getUuid())) {
				// a night has been slept through
				Progress.Data d = Progress.of(p.getUuid());
				d.nights++;
				d.sinceNightmare++;
				d.ambientCooldown = 6000 + w.getRandom().nextInt(6000);
				Progress.save();
				if (shouldNightmare(d, w.getRandom())) {
					// give vanilla a second to finish the wake-up before the world goes dark
					PENDING.put(p.getUuid(), new Pending(30, pos.toImmutable()));
				}
			}
		});

		ServerLifecycleEvents.SERVER_STARTED.register(Progress::load);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> Progress.save());

		// nobody dies in a nightmare
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
			!(entity instanceof ServerPlayerEntity p && isActive(p)));

		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			ServerPlayerEntity p = handler.getPlayer();
			State s = ACTIVE.get(p.getUuid());
			if (s != null) {
				finish(p, s, true);
			}
			PENDING.remove(p.getUuid());
			BEDS.remove(p.getUuid());
			EPILOGUE.remove(p.getUuid());
		});
	}

	public static boolean isActive(ServerPlayerEntity p) {
		return ACTIVE.containsKey(p.getUuid());
	}

	private static State state(ServerPlayerEntity p) {
		return ACTIVE.get(p.getUuid());
	}

	// ------------------------------------------------------------------ lifecycle

	/** Operator/test start: does not count towards the natural limit. */
	public static boolean start(ServerPlayerEntity p, BlockPos bed) {
		return start(p, bed, false);
	}

	private static boolean start(ServerPlayerEntity p, BlockPos bed, boolean natural) {
		if (isActive(p) || !(p.getEntityWorld() instanceof ServerWorld w)) {
			return false;
		}
		if (natural) {
			Progress.Data d = Progress.of(p.getUuid());
			d.nightmares++;
			d.sinceNightmare = 0;
			Progress.save();
		}
		State s = new State();
		s.world = w;
		s.bed = bed;
		s.total = 3000 + w.getRandom().nextInt(900);
		s.next = 140;
		teleportAway(p, w);
		ACTIVE.put(p.getUuid(), s);
		ServerPlayNetworking.send(p, new Payloads.NightmareState(1, s.total));
		return true;
	}

	public static void stop(ServerPlayerEntity p) {
		State s = state(p);
		if (s != null) {
			finish(p, s, true);
		}
	}

	private static void finish(ServerPlayerEntity p, State s, boolean goHome) {
		for (AdminEntity e : s.ents) {
			if (!e.isRemoved()) {
				e.discard();
			}
		}
		s.ents.clear();
		restore(s);
		ACTIVE.remove(p.getUuid());
		ServerPlayNetworking.send(p, new Payloads.NightmareState(0, 0));
		if (goHome) {
			double x = s.bed.getX() + 0.5;
			double y = s.bed.getY() + 0.6;
			double z = s.bed.getZ() + 0.5;
			p.teleport(s.world, x, y, z, Set.<PositionFlag>of(), p.getYaw(), 0.0f, true);
			p.sendMessage(Text.literal("Это был сон?"), true);
			EPILOGUE.put(p.getUuid(), 100);
		}
	}

	private static void tick(MinecraftServer server) {
		// delayed starts
		Iterator<Map.Entry<UUID, Pending>> pi = PENDING.entrySet().iterator();
		while (pi.hasNext()) {
			Map.Entry<UUID, Pending> en = pi.next();
			Pending pd = en.getValue();
			if (pd.ticks() > 1) {
				en.setValue(new Pending(pd.ticks() - 1, pd.bed()));
				continue;
			}
			pi.remove();
			ServerPlayerEntity p = server.getPlayerManager().getPlayer(en.getKey());
			if (p != null) {
				start(p, pd.bed(), true);
			}
		}

		// small hints in the normal world: only once the first night has been slept through, and rarely
		if (server.getTicks() % 20 == 0) {
			for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
				ambientHint(p);
			}
		}

		// epilogue: keep the question on screen for a moment after waking up
		Iterator<Map.Entry<UUID, Integer>> ei = EPILOGUE.entrySet().iterator();
		while (ei.hasNext()) {
			Map.Entry<UUID, Integer> en = ei.next();
			int left = en.getValue() - 1;
			ServerPlayerEntity p = server.getPlayerManager().getPlayer(en.getKey());
			if (p == null || left <= 0) {
				ei.remove();
				continue;
			}
			if (left % 40 == 0) {
				p.sendMessage(Text.literal("Это был сон?"), true);
			}
			en.setValue(left);
		}

		// running nightmares
		List<UUID> ids = new ArrayList<>(ACTIVE.keySet());
		for (UUID id : ids) {
			State s = ACTIVE.get(id);
			ServerPlayerEntity p = server.getPlayerManager().getPlayer(id);
			if (s == null) {
				continue;
			}
			if (p == null) {
				restore(s);
				ACTIVE.remove(id);
				continue;
			}
			step(p, s);
		}
	}

	/**
	 * Escalation outside the nightmare. Before the first night is slept through: nothing at all.
	 * After it: very rare knocks and whispers at night. After the second: now and then something stands far
	 * away in the dark and is gone when you look at it. Roughly one hint every 10 to 25 minutes.
	 */
	private static void ambientHint(ServerPlayerEntity p) {
		if (isActive(p) || PENDING.containsKey(p.getUuid()) || p.isSpectator()) {
			return;
		}
		Progress.Data d = Progress.of(p.getUuid());
		if (d.nights < 1) {
			return;
		}
		if (d.ambientCooldown > 0) {
			d.ambientCooldown -= 20;
			return;
		}
		if (!(p.getEntityWorld() instanceof ServerWorld w) || w.getRegistryKey() != World.OVERWORLD || w.isDay()) {
			return;
		}
		Random r = w.getRandom();
		d.ambientCooldown = 12000 + r.nextInt(18000);
		if (d.nights >= 2 && r.nextInt(100) < 40) {
			EntityType<? extends AdminEntity> type = r.nextBoolean() ? ModEntities.ADMINISTRATION : ModEntities.DEV;
			if (spawnNear(p, type, 16.0 + r.nextDouble() * 6.0, true)) {
				return;
			}
		}
		ServerPlayNetworking.send(p, new Payloads.Scare(r.nextInt(100) < 60 ? 3 : 2));
	}

	private static void step(ServerPlayerEntity p, State s) {
		s.age++;
		if (s.age >= s.total) {
			finish(p, s, true);
			return;
		}

		// delayed fake chat lines
		Iterator<Msg> mi = s.msgs.iterator();
		while (mi.hasNext()) {
			Msg m = mi.next();
			if (m.tick() <= s.age) {
				p.sendMessage(m.text());
				mi.remove();
			}
		}

		if (s.age == 100) {
			ServerPlayNetworking.send(p, new Payloads.Scare(2));
		}
		if (s.age == s.total - 170) {
			ServerPlayNetworking.send(p, new Payloads.Scare(1));
			ServerPlayNetworking.send(p, new Payloads.Glitch(2, 6));
		}
		if (s.age > s.total - 170 && s.age % 25 == 0) {
			ServerPlayNetworking.send(p, new Payloads.Glitch(0, 8));
		}

		if (s.age == s.next && s.age < s.total - 260) {
			event(p, s);
			s.next = s.age + 220 + s.world.getRandom().nextInt(240);
		}
	}

	private static void event(ServerPlayerEntity p, State s) {
		ServerWorld w = s.world;
		Random r = w.getRandom();
		s.ents.removeIf(AdminEntity::isRemoved);
		int roll = r.nextInt(10);
		boolean crowded = s.ents.size() >= 2;
		switch (roll) {
			case 0, 1 -> {
				if (crowded || !spawnNear(p, ModEntities.ADMINISTRATION, 11.0 + r.nextDouble() * 3.0)) {
					placeSign(p, s);
				}
			}
			case 2, 3 -> {
				if (crowded || !spawnNear(p, ModEntities.DEV, 11.0 + r.nextDouble() * 3.0)) {
					fakeMessage(p, s);
				}
			}
			case 4 -> placeSign(p, s);
			case 5 -> placeStructure(p, s);
			case 6 -> wipe(p);
			case 7 -> ServerPlayNetworking.send(p, new Payloads.Scare(3));
			case 8 -> fakeMessage(p, s);
			default -> ServerPlayNetworking.send(p, new Payloads.Scare(2));
		}
	}

	// ------------------------------------------------------------------ spawning

	public static boolean spawnNear(ServerPlayerEntity p, EntityType<? extends AdminEntity> type, double dist) {
		return spawnNear(p, type, dist, false);
	}

	/** glimpse = a harmless sighting in the normal world: it only stands there and vanishes when noticed. */
	public static boolean spawnNear(ServerPlayerEntity p, EntityType<? extends AdminEntity> type, double dist, boolean glimpse) {
		if (!(p.getEntityWorld() instanceof ServerWorld w)) {
			return false;
		}
		Random r = w.getRandom();
		for (int i = 0; i < 12; i++) {
			double ang = r.nextDouble() * Math.PI * 2.0;
			double x = p.getX() + Math.cos(ang) * dist;
			double z = p.getZ() + Math.sin(ang) * dist;
			Integer y = findStand(w, MathHelper.floor(x), MathHelper.floor(z), p.getBlockY());
			if (y == null) {
				continue;
			}
			AdminEntity e = type.create(w, SpawnReason.EVENT);
			if (e == null) {
				return false;
			}
			e.setGlimpse(glimpse);
			e.refreshPositionAndAngles(x, y, z, 0.0f, 0.0f);
			w.spawnEntity(e);
			State s = state(p);
			if (s != null) {
				s.ents.add(e);
			}
			if (!glimpse) {
				ServerPlayNetworking.send(p, new Payloads.Scare(5));
			}
			return true;
		}
		return false;
	}

	/** Finds a y where something can stand (solid ground below, two free blocks), searching around aroundY. */
	public static Integer findStand(ServerWorld w, int x, int z, int aroundY) {
		for (int dy = 4; dy >= -8; dy--) {
			int y = aroundY + dy;
			BlockPos pos = new BlockPos(x, y, z);
			BlockPos below = pos.down();
			BlockState b = w.getBlockState(below);
			BlockState f = w.getBlockState(pos);
			BlockState h = w.getBlockState(pos.up());
			if (b.isAir() || !b.getFluidState().isEmpty() || !b.isSolidBlock(w, below)) {
				continue;
			}
			boolean feetFree = (f.isAir() || f.isReplaceable()) && f.getFluidState().isEmpty();
			boolean headFree = (h.isAir() || h.isReplaceable()) && h.getFluidState().isEmpty();
			if (feetFree && headFree) {
				return y;
			}
		}
		return null;
	}

	private static void teleportAway(ServerPlayerEntity p, ServerWorld w) {
		if (w.getRegistryKey() != World.OVERWORLD) {
			return;
		}
		Random r = w.getRandom();
		for (int i = 0; i < 20; i++) {
			double ang = r.nextDouble() * Math.PI * 2.0;
			double dist = 90.0 + r.nextDouble() * 110.0;
			int x = MathHelper.floor(p.getX() + Math.cos(ang) * dist);
			int z = MathHelper.floor(p.getZ() + Math.sin(ang) * dist);
			int y = w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z);
			BlockPos feet = new BlockPos(x, y, z);
			BlockState below = w.getBlockState(feet.down());
			BlockState here = w.getBlockState(feet);
			if (below.isAir() || !below.getFluidState().isEmpty()) {
				continue;
			}
			if (!(here.isAir() || here.isReplaceable()) || !here.getFluidState().isEmpty()) {
				continue;
			}
			p.teleport(w, x + 0.5, y, z + 0.5, Set.<PositionFlag>of(), p.getYaw(), 0.0f, true);
			return;
		}
	}

	// ------------------------------------------------------------------ tracked block changes

	private static boolean place(State s, BlockPos pos, BlockState ns) {
		ServerWorld w = s.world;
		BlockState old = w.getBlockState(pos);
		if (!(old.isAir() || old.isReplaceable()) || !old.getFluidState().isEmpty()) {
			return false;
		}
		if (w.getBlockEntity(pos) != null) {
			return false;
		}
		s.saved.add(new Saved(pos.toImmutable(), old));
		w.setBlockState(pos, ns, Block.NOTIFY_ALL);
		return true;
	}

	private static void replaceTracked(State s, BlockPos pos, BlockState ns) {
		s.saved.add(new Saved(pos.toImmutable(), s.world.getBlockState(pos)));
		s.world.setBlockState(pos, ns, Block.NOTIFY_ALL);
	}

	private static void restore(State s) {
		for (int i = s.saved.size() - 1; i >= 0; i--) {
			Saved v = s.saved.get(i);
			s.world.setBlockState(v.pos(), v.old(), Block.NOTIFY_ALL);
		}
		s.saved.clear();
	}

	// ------------------------------------------------------------------ powers

	/** Administration: strange buildings, signs, and wiping the textures for a while. */
	public static void adminPower(ServerWorld w, ServerPlayerEntity p) {
		State s = state(p);
		int roll = w.getRandom().nextInt(3);
		if (s == null) {
			wipe(p);
			return;
		}
		switch (roll) {
			case 0 -> placeStructure(p, s);
			case 1 -> placeSign(p, s);
			default -> wipe(p);
		}
	}

	/** Dev: fake server messages, puts out your torches, glitches. */
	public static void devPower(ServerWorld w, ServerPlayerEntity p) {
		State s = state(p);
		int roll = w.getRandom().nextInt(3);
		switch (roll) {
			case 0 -> {
				if (s != null) {
					snuff(p, s);
				} else {
					fakeMessage(p, null);
				}
			}
			case 1 -> fakeMessage(p, s);
			default -> {
				ServerPlayNetworking.send(p, new Payloads.Glitch(0, 14));
				ServerPlayNetworking.send(p, new Payloads.Scare(4));
			}
		}
	}

	private static void wipe(ServerPlayerEntity p) {
		int ticks = 60 + p.getEntityWorld().getRandom().nextInt(60);
		ServerPlayNetworking.send(p, new Payloads.Scare(4));
		ServerPlayNetworking.send(p, new Payloads.Glitch(1, ticks));
	}

	private static void fakeMessage(ServerPlayerEntity p, State s) {
		Random r = p.getEntityWorld().getRandom();
		String coords = p.getBlockX() + " " + p.getBlockY() + " " + p.getBlockZ();
		Text[] pool = {
			Text.literal("<Dev> ты не должен здесь быть"),
			Text.literal("<Dev> " + coords),
			Text.literal("<Administration> я вижу тебя"),
			Text.literal("<Administration> проснись"),
			Text.literal("Dev joined the game").formatted(Formatting.YELLOW),
			Text.literal("Administration joined the game").formatted(Formatting.YELLOW),
			Text.literal("<Dev> /kill " + p.getName().getString()),
		};
		Text pick = pool[r.nextInt(pool.length)];
		p.sendMessage(pick);
		ServerPlayNetworking.send(p, new Payloads.Scare(3));
		// the "joined" lines are followed by a "left" line a moment later
		if (s != null && pick.getString().endsWith("joined the game")) {
			String who = pick.getString().replace(" joined the game", "");
			s.msgs.add(new Msg(s.age + 80, Text.literal(who + " left the game").formatted(Formatting.YELLOW)));
		}
	}

	private static void snuff(ServerPlayerEntity p, State s) {
		ServerWorld w = s.world;
		BlockPos c = p.getBlockPos();
		int n = 0;
		for (int dx = -9; dx <= 9 && n < 8; dx++) {
			for (int dy = -4; dy <= 4 && n < 8; dy++) {
				for (int dz = -9; dz <= 9 && n < 8; dz++) {
					BlockPos pos = c.add(dx, dy, dz);
					BlockState bs = w.getBlockState(pos);
					if (bs.isOf(Blocks.TORCH) || bs.isOf(Blocks.WALL_TORCH) || bs.isOf(Blocks.SOUL_TORCH)
						|| bs.isOf(Blocks.SOUL_WALL_TORCH) || bs.isOf(Blocks.LANTERN) || bs.isOf(Blocks.SOUL_LANTERN)) {
						replaceTracked(s, pos, Blocks.AIR.getDefaultState());
						n++;
					}
				}
			}
		}
		ServerPlayNetworking.send(p, new Payloads.Scare(3));
		if (n > 0) {
			ServerPlayNetworking.send(p, new Payloads.Glitch(0, 8));
		}
	}

	private static BlockPos ahead(ServerPlayerEntity p, State s, int dist, int lateral) {
		Vec3d look = p.getRotationVector();
		double lx = look.x;
		double lz = look.z;
		double len = Math.hypot(lx, lz);
		if (len < 1.0e-3) {
			lx = 0.0;
			lz = 1.0;
			len = 1.0;
		}
		lx /= len;
		lz /= len;
		int x = MathHelper.floor(p.getX() + lx * dist - lz * lateral);
		int z = MathHelper.floor(p.getZ() + lz * dist + lx * lateral);
		Integer y = findStand(s.world, x, z, p.getBlockY());
		return y == null ? null : new BlockPos(x, y, z);
	}

	private static void placeSign(ServerPlayerEntity p, State s) {
		Random r = s.world.getRandom();
		BlockPos pos = ahead(p, s, 4 + r.nextInt(2), r.nextInt(5) - 2);
		if (pos == null) {
			return;
		}
		double dx = pos.getX() + 0.5 - p.getX();
		double dz = pos.getZ() + 0.5 - p.getZ();
		float yaw = (float) (MathHelper.atan2(-dx, dz) * 180.0 / Math.PI);
		int rot = MathHelper.floor((180.0f + yaw) * 16.0f / 360.0f + 0.5f) & 15;
		BlockState sign = Blocks.OAK_SIGN.getDefaultState().with(SignBlock.ROTATION, rot);
		if (!place(s, pos, sign)) {
			return;
		}
		if (s.world.getBlockEntity(pos) instanceof SignBlockEntity be) {
			String[] lines = SIGNS[r.nextInt(SIGNS.length)];
			SignText t = new SignText();
			for (int i = 0; i < lines.length && i < 4; i++) {
				t = t.withMessage(i, Text.literal(lines[i]));
			}
			t = t.withColor(DyeColor.RED).withGlowing(true);
			be.setText(t, true);
			be.markDirty();
		}
		ServerPlayNetworking.send(p, new Payloads.Scare(3));
	}

	private static void placeStructure(ServerPlayerEntity p, State s) {
		Random r = s.world.getRandom();
		BlockPos base = ahead(p, s, 5 + r.nextInt(3), r.nextInt(7) - 3);
		if (base == null) {
			return;
		}
		int kind = r.nextInt(3);
		switch (kind) {
			case 0 -> {
				// monolith
				for (int i = 0; i < 7; i++) {
					place(s, base.up(i), Blocks.POLISHED_BLACKSTONE.getDefaultState());
				}
				place(s, base.up(7), Blocks.CRYING_OBSIDIAN.getDefaultState());
			}
			case 1 -> {
				// a gate that leads nowhere
				for (int i = 0; i < 5; i++) {
					place(s, base.add(-2, i, 0), Blocks.OBSIDIAN.getDefaultState());
					place(s, base.add(2, i, 0), Blocks.OBSIDIAN.getDefaultState());
				}
				for (int dx = -2; dx <= 2; dx++) {
					place(s, base.add(dx, 5, 0), Blocks.OBSIDIAN.getDefaultState());
				}
			}
			default -> {
				// scarecrow staring at you
				Direction face = Direction.getFacing(p.getX() - base.getX(), 0.0, p.getZ() - base.getZ());
				for (int i = 0; i < 3; i++) {
					place(s, base.up(i), Blocks.OAK_FENCE.getDefaultState());
				}
				place(s, base.up(3), Blocks.HAY_BLOCK.getDefaultState());
				place(s, base.up(4), Blocks.CARVED_PUMPKIN.getDefaultState().with(HorizontalFacingBlock.FACING, face));
			}
		}
		ServerPlayNetworking.send(p, new Payloads.Scare(5));
	}

	private Nightmare() {
	}
}
