package dev.devadmins;

import net.minecraft.server.MinecraftServer;
import net.minecraft.util.WorldSavePath;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * How far each player has got into the horror. The mod starts completely calm: nothing happens until the
 * first night has been slept through. Saved per world next to the level data.
 */
public final class Progress {
	public static final class Data {
		/** Nights slept through (woke up in daylight). */
		public int nights;
		/** Natural nightmares (teleports to the dark world) experienced so far. */
		public int nightmares;
		/** Nights slept since the last nightmare. */
		public int sinceNightmare;
		/** Ticks until the next small hint may happen. Not saved. */
		public int ambientCooldown = 9000;
	}

	/**
	 * The look of Administration changes very slowly: nights slept through before each change.
	 * (Roughly: stage 1 after ~12 nights, stage 2 after ~28, the last one after ~50.)
	 */
	private static final int STAGE_1_NIGHTS = 12;
	private static final int STAGE_2_NIGHTS = 28;
	private static final int STAGE_3_NIGHTS = 50;

	public static int stage(Data d) {
		if (d.nights >= STAGE_3_NIGHTS) {
			return 3;
		}
		if (d.nights >= STAGE_2_NIGHTS) {
			return 2;
		}
		return d.nights >= STAGE_1_NIGHTS ? 1 : 0;
	}

	private static final Map<UUID, Data> MAP = new HashMap<>();
	private static Path file;

	public static Data of(UUID id) {
		return MAP.computeIfAbsent(id, k -> new Data());
	}

	public static void load(MinecraftServer server) {
		MAP.clear();
		file = server.getSavePath(WorldSavePath.ROOT).resolve("devadmins_progress.txt");
		try {
			if (Files.exists(file)) {
				for (String line : Files.readAllLines(file)) {
					String[] a = line.trim().split("\\s+");
					if (a.length < 4) {
						continue;
					}
					Data d = new Data();
					d.nights = Integer.parseInt(a[1]);
					d.nightmares = Integer.parseInt(a[2]);
					d.sinceNightmare = Integer.parseInt(a[3]);
					MAP.put(UUID.fromString(a[0]), d);
				}
			}
		} catch (IOException | RuntimeException e) {
			DevAdmins.LOGGER.warn("Could not read DevAdmins progress", e);
		}
	}

	public static void save() {
		if (file == null) {
			return;
		}
		List<String> lines = new ArrayList<>();
		for (Map.Entry<UUID, Data> en : MAP.entrySet()) {
			Data d = en.getValue();
			lines.add(en.getKey() + " " + d.nights + " " + d.nightmares + " " + d.sinceNightmare);
		}
		try {
			Files.write(file, lines);
		} catch (IOException e) {
			DevAdmins.LOGGER.warn("Could not save DevAdmins progress", e);
		}
	}

	private Progress() {
	}
}
