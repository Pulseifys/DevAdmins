package dev.devadmins.client;

import dev.devadmins.ModSounds;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvent;

import java.util.Random;

/** Everything the client knows about the current nightmare. All timings are in ticks (1 tick = 50 ms). */
public final class ClientState {
	private static final Random RNG = new Random();

	public static boolean active;
	public static int total = 3000;
	public static int age;

	/** 0 = normal world, 1 = full nightmare darkness. Smoothed. */
	public static float darkness;

	public static int glitchKind;
	public static int glitchTicks;
	public static int glitchMax = 1;
	public static boolean screaming;
	public static long tickCount;

	/** Volume of the looping drone, written here, read by {@link DroneSound}. */
	public static float droneVolume;

	private static boolean droneStarted;
	private static int silence;
	private static int fadeIn;
	private static int nextSpikeAt;

	public static void onState(int mode, int ticks) {
		if (mode == 1) {
			active = true;
			total = Math.max(600, ticks);
			age = 0;
			screaming = false;
			droneStarted = false;
			silence = 0;
			fadeIn = 0;
			nextSpikeAt = 500 + RNG.nextInt(400);
		} else {
			active = false;
			screaming = false;
		}
	}

	public static void glitch(int kind, int ticks) {
		glitchKind = kind;
		glitchTicks = ticks;
		glitchMax = Math.max(1, ticks);
	}

	public static void scare(int kind) {
		switch (kind) {
			case 0 -> {
				play(ModSounds.SPIKE, 1.0f, true);
				glitch(2, 10);
			}
			case 1 -> {
				screaming = true;
				play(ModSounds.SCREAM, 1.0f, false);
			}
			case 2 -> play(ModSounds.WHISPERS, 0.55f, false);
			case 3 -> play(ModSounds.KNOCK, 0.8f, false);
			case 4 -> play(ModSounds.STATIC, 0.7f, false);
			default -> play(ModSounds.APPEAR, 0.7f, false);
		}
	}

	private static void play(SoundEvent sound, float volume, boolean master) {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (master) {
			mc.getSoundManager().play(PositionedSoundInstance.ui(sound, 1.0f, volume));
		} else {
			mc.getSoundManager().play(PositionedSoundInstance.ambient(sound, 1.0f, volume));
		}
	}

	public static void tick(MinecraftClient mc) {
		tickCount++;
		if (mc.world == null) {
			active = false;
			darkness = 0.0f;
			glitchTicks = 0;
			droneVolume = 0.0f;
			return;
		}

		float target = active ? 1.0f : 0.0f;
		float speed = active ? 1.0f / 60.0f : 1.0f / 40.0f;
		float diff = target - darkness;
		darkness += Math.signum(diff) * Math.min(Math.abs(diff), speed);

		if (glitchTicks > 0) {
			glitchTicks--;
		}

		if (!active) {
			droneVolume = Math.max(0.0f, droneVolume - 0.02f);
			return;
		}

		age++;

		// the drone: very quiet, creeping up very slowly
		float creep = 0.07f + 0.33f * Math.min(1.0f, age / (float) total);
		float vol = creep * Math.min(1.0f, age / 80.0f);
		if (silence > 0) {
			silence--;
			vol = 0.0f;
			if (silence == 0) {
				// the sudden ~50 ms burst, then the drone slowly returns
				play(ModSounds.SPIKE, 1.0f, true);
				glitch(0, 4);
				fadeIn = 40;
			}
		} else if (fadeIn > 0) {
			vol *= 1.0f - fadeIn / 40.0f;
			fadeIn--;
		}
		droneVolume = vol;

		if (!droneStarted && vol > 0.02f) {
			droneStarted = true;
			mc.getSoundManager().play(new DroneSound());
		}

		// dead silence for 1.5 s before every spike
		if (age == nextSpikeAt - 30 && age < total - 400) {
			silence = 30;
			nextSpikeAt += 700 + RNG.nextInt(700);
		}

		if (age == total - 340) {
			play(ModSounds.HEARTBEAT, 0.9f, false);
		}
		if (age == total - 330 + 160) {
			play(ModSounds.HEARTBEAT, 1.0f, false);
		}
	}

	private ClientState() {
	}
}
