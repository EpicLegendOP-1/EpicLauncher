package com.epicstudios.epiclauncher.legacy;

import com.epicstudios.epiclauncher.client.EpicClient;
import com.epicstudios.epiclauncher.client.Game;
import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.client.rewind.Rewind;
import com.epicstudios.epiclauncher.lock.Lock;
import net.fabricmc.api.ClientModInitializer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/** Epic Client for Minecraft 1.8.9. */
public class LegacyMod implements ClientModInitializer {
	public static final Logger LOG = LogManager.getLogger("Epic Client");
	private static boolean ready;

	@Override
	public void onInitializeClient() { if (Lock.open()) start(); }

	/** Runs before Minecraft reads its options, whichever of the two calls comes first. */
	public static void start() {
		if (ready) return;
		ready = true;
		Game.I = new LegacyGame();
		Rewind.I = new LegacyRewind();
		EpicClient.init();
		LOG.info("Epic Client loaded with {} mods", Modules.ALL.size());
	}
}
