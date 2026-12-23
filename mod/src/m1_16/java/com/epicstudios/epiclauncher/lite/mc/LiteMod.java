package com.epicstudios.epiclauncher.lite.mc;

import net.fabricmc.api.ClientModInitializer;
import org.apache.logging.log4j.LogManager;

public class LiteMod implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		if (!com.epicstudios.epiclauncher.lock.Lock.open()) return;
		LogManager.getLogger("Epic Client").info("Epic Client in-game UI loaded");
	}
}
