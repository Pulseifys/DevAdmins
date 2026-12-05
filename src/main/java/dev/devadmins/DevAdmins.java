package dev.devadmins;

import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class DevAdmins implements ModInitializer {
	public static final String MOD_ID = "devadmins";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		ModSounds.init();
		Payloads.register();
		ModEntities.init();
		Nightmare.init();
		DevAdminsCommands.init();
		LOGGER.info("DevAdmins loaded. Sleep tight.");
	}
}
