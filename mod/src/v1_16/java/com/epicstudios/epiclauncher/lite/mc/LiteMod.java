package com.epicstudios.epiclauncher.lite.mc;

import com.epicstudios.epiclauncher.client.EpicClient;
import com.epicstudios.epiclauncher.client.Game;
import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.client.rewind.Rewind;
import com.epicstudios.epiclauncher.client.rewind.Rewind16;
import com.epicstudios.epiclauncher.platform.Game16;
import com.epicstudios.epiclauncher.lock.Lock;
import net.fabricmc.api.ClientModInitializer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/** Epic Client for Minecraft 1.16.5. It works without Fabric API. */
public class LiteMod implements ClientModInitializer {
	public static final Logger LOG = LogManager.getLogger("Epic Client");
	private static boolean ready;

	@Override
	public void onInitializeClient() { if (Lock.open()) start(); }

	/** Runs before Minecraft reads its options, whichever of the two calls comes first. */
	public static void start() {
		if (ready) return;
		ready = true;
		Game.I = new Game16();
		Rewind.I = new Rewind16();
		EpicClient.init();
		LOG.info("Epic Client loaded with {} mods", Modules.ALL.size());
	}
}
