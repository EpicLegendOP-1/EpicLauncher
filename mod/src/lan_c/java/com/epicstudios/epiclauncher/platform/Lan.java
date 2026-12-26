package com.epicstudios.epiclauncher.platform;

import net.minecraft.server.MinecraftServer;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;
import net.minecraft.server.players.PlayerList;

/** Opening the own world to others, for Minecraft 26.3 and newer. */
final class Lan {
	private Lan() {}

	/** Friends get no commands and the world's own game mode. */
	static boolean open(IntegratedServer s, int port) { return s.publishServer(MinecraftServer.MultiplayerScope.LAN, false, port); }

	static void operator(PlayerList l, ServerPlayer p, boolean on) {
		if (on) l.op(new NameAndId(p.getGameProfile()));
		else l.deop(new NameAndId(p.getGameProfile()));
	}
}
