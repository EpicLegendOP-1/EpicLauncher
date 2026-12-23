package com.epicstudios.epiclauncher.legacy;

import com.epicstudios.epiclauncher.client.Stats;
import net.minecraft.client.MinecraftClient;

/** This Minecraft only says who got hurt, not by whom: a hurt entity the player just attacked counts as theirs. */
public final class Fights {
	private static int target = -1;
	private static long when;

	private Fights() {}

	public static void attacked(int id) {
		target = id;
		when = System.currentTimeMillis();
	}

	public static void hurt(int id) {
		int self = MinecraftClient.getInstance().field_3805.getEntityId();
		boolean mine = id == target && System.currentTimeMillis() - when < 700;
		Stats.damage(id, mine ? self : -1, self);
		if (mine) target = -1;
	}
}
