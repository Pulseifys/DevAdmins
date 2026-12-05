package dev.devadmins.client;

import dev.devadmins.ModSounds;
import net.minecraft.client.sound.MovingSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.sound.SoundCategory;

/** Looping dark ambience whose volume is driven by {@link ClientState} every tick. */
public class DroneSound extends MovingSoundInstance {
	public DroneSound() {
		super(ModSounds.DRONE, SoundCategory.AMBIENT, SoundInstance.createRandom());
		this.repeat = true;
		this.repeatDelay = 0;
		this.volume = 0.05f;
		this.attenuationType = SoundInstance.AttenuationType.NONE;
		this.relative = true;
	}

	@Override
	public boolean shouldAlwaysPlay() {
		return true;
	}

	@Override
	public void tick() {
		this.volume = ClientState.droneVolume;
		if (!ClientState.active && ClientState.droneVolume <= 0.001f) {
			this.setDone();
		}
	}
}
