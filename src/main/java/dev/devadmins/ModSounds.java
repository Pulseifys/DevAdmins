package dev.devadmins;

import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

public final class ModSounds {
	public static final SoundEvent DRONE = reg("drone");
	public static final SoundEvent SPIKE = reg("spike");
	public static final SoundEvent WHISPERS = reg("whispers");
	public static final SoundEvent SCREAM = reg("scream");
	public static final SoundEvent HEARTBEAT = reg("heartbeat");
	public static final SoundEvent KNOCK = reg("knock");
	public static final SoundEvent STATIC = reg("static");
	public static final SoundEvent APPEAR = reg("appear");

	private static SoundEvent reg(String name) {
		Identifier id = Identifier.of(DevAdmins.MOD_ID, name);
		return Registry.register(Registries.SOUND_EVENT, id, SoundEvent.of(id));
	}

	public static void init() {
	}

	private ModSounds() {
	}
}
