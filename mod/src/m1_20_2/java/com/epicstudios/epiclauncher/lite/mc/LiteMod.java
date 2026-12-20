package com.epicstudios.epiclauncher.lite.mc;

import net.fabricmc.api.ClientModInitializer;
import org.apache.logging.log4j.LogManager;

public class LiteMod implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		LogManager.getLogger("Epic Launcher").info("Epic Launcher in-game UI loaded");
	}
}
