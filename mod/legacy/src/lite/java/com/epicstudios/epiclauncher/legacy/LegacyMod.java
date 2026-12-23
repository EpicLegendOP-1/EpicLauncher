package com.epicstudios.epiclauncher.legacy;

import net.fabricmc.api.ClientModInitializer;
import org.apache.logging.log4j.LogManager;

public class LegacyMod implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		if (!com.epicstudios.epiclauncher.lock.Lock.open()) return;
		LogManager.getLogger("Epic Client").info("Epic Client in-game UI loaded");
	}
}
