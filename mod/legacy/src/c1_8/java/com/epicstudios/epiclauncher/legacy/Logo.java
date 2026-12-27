package com.epicstudios.epiclauncher.legacy;

import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.client.mods.EpicLogo;
import com.epicstudios.epiclauncher.client.mods.Rank;
import com.mojang.blaze3d.platform.GlStateManager;
import java.util.UUID;
import org.lwjgl.opengl.GL11;

/** Draws the Epic Client logo in the middle of a text, and the ranks in any color. */
public final class Logo {
	/**
	 * Minecraft's own codes only know 16 colors, so these 256 letters, which draw nothing, change the color of what follows.
	 * When all are taken, the oldest gets a new color. A text is made again for every frame, so nothing old is on the screen.
	 */
	private static final char FIRST = '\uEC00';
	private static final int[] COLORS = new int[256];
	private static int taken;

	private Logo() {}

	public static boolean isColor(char c) { return c >= FIRST && c < FIRST + COLORS.length; }

	/** Like Minecraft's own colors, a shadow has a quarter of the brightness. */
	public static void color(char c, boolean shadow, float alpha) {
		int rgb = COLORS[c - FIRST];
		if (shadow) rgb = (rgb & 0xFCFCFC) >> 2;
		Letters.colour((rgb >> 16) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f, alpha);
	}

	private static char color(int rgb) {
		for (int i = Math.min(taken, COLORS.length) - 1; i >= 0; i--) if (COLORS[i] == rgb) return (char) (FIRST + i);
		int i = taken++ % COLORS.length;
		if (taken == 2 * COLORS.length) taken = COLORS.length;
		COLORS[i] = rgb;
		return (char) (FIRST + i);
	}

	/** "red" to "blue" is the color the rest of the text goes on with. The font sets its picture again for every letter. */
	public static void draw(float x, float y, float alpha, float red, float green, float blue) {
		if (!Tex.bind(EpicLogo.PICTURE)) return;
		GlStateManager.enableBlend();
		GlStateManager.color(1, 1, 1, alpha);
		float r = x + EpicLogo.SIZE, t = y - 1, b = t + EpicLogo.SIZE;
		GL11.glBegin(GL11.GL_TRIANGLE_STRIP);
		GL11.glTexCoord2f(0, 0);
		GL11.glVertex3f(x, t, 0);
		GL11.glTexCoord2f(0, 1);
		GL11.glVertex3f(x, b, 0);
		GL11.glTexCoord2f(1, 0);
		GL11.glVertex3f(r, t, 0);
		GL11.glTexCoord2f(1, 1);
		GL11.glVertex3f(r, b, 0);
		GL11.glEnd();
		GlStateManager.color(red, green, blue, alpha);
	}

	/** The name with the logo in front of it, and the player's rank if they have one, which colors the name too. */
	public static String before(String name, UUID player, String plain) {
		Rank rank = Modules.LOGO.rank(player);
		if (rank == null) return EpicLogo.SIGN + name;
		StringBuilder s = new StringBuilder().append(EpicLogo.SIGN);
		for (int i = 0; i < rank.name.length(); i++) {
			if (i == 0 || rank.glints) s.append(color(rank.colorAt(i, plain)));
			s.append(rank.name.charAt(i));
		}
		s.append("\u00a7r ");
		int at = Modules.LOGO.nameIn(name, plain);
		if (at < 0) return s.append(name).toString(); // the name has its usual color
		s.append(name, 0, at);
		for (int i = 0; i < plain.length(); i++) {
			if (i == 0 || rank.glintsName()) s.append(color(rank.nameColorAt(i, plain)));
			s.append(plain.charAt(i));
		}
		return s.append("\u00a7r").append(codes(name, at)).append(name, at + plain.length(), name.length()).toString();
	}

	/** Minecraft's color and style codes that are on at this place. */
	private static String codes(String s, int end) {
		String on = "";
		for (int i = 0; i + 1 < end; i++) {
			if (s.charAt(i) != '\u00a7') continue;
			char c = Character.toLowerCase(s.charAt(++i));
			if (c == 'r') on = "";
			else if (c >= 'k' && c <= 'o') on += "\u00a7" + c;
			else on = "\u00a7" + c;
		}
		return on;
	}
}
