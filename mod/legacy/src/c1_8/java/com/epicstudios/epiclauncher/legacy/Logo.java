package com.epicstudios.epiclauncher.legacy;

import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.client.mods.EpicLogo;
import com.epicstudios.epiclauncher.client.mods.Rank;
import com.mojang.blaze3d.platform.GlStateManager;
import java.util.UUID;
import org.lwjgl.opengl.GL11;

/** Draws the Epic Client logo in the middle of a text. */
public final class Logo {
	private Logo() {}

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

	/** The name with the logo in front of it, and the player's rank if they have one. */
	public static String before(String name, UUID player) {
		Rank rank = Modules.LOGO.rank(player);
		return EpicLogo.SIGN + (rank == null ? name : rank.coded() + " " + name);
	}
}
