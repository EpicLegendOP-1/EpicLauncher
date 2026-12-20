package com.epicstudios.epiclauncher.legacy;

import net.fabricmc.api.ClientModInitializer;
import org.apache.logging.log4j.LogManager;

public class LegacyMod implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		LogManager.getLogger("Epic Launcher").info("Epic Launcher in-game UI loaded");
	}
}
