package com.epicstudios.epiclauncher.legacy;

import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.client.mods.Pets;
import com.mojang.blaze3d.platform.GLX;
import com.mojang.blaze3d.platform.GlStateManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Tessellator;
import net.minecraft.entity.Entity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;

/** Draws the pets (see Pets) right after the entities, while Minecraft still has the light of the blocks on. */
public final class PetPainter {
	private PetPainter() {}

	/** camera: the entity the world is drawn around. */
	public static void draw(Entity camera, float t) {
		final MinecraftClient mc = MinecraftClient.getInstance();
		GlStateManager.disableLighting();
		GlStateManager.disableCull();
		GlStateManager.color(1, 1, 1, 1);
		Modules.PETS.draw(camera.prevTickX + (camera.x - camera.prevTickX) * t, camera.prevTickY + (camera.y - camera.prevTickY) * t, camera.prevTickZ + (camera.z - camera.prevTickZ) * t, t, (texture, v, glow, end, x, y, z) -> {
			mc.getTextureManager().bindTexture((Identifier) texture);
			int light = mc.world.getLightmapCoordinates(MathHelper.floor(x), MathHelper.floor(y + 0.4), MathHelper.floor(z), 0);
			sides(v, 0, glow, light);
			sides(v, glow, end, 0xF000F0);
		});
		GlStateManager.enableCull();
		// the game turns its own light on again behind this
	}

	private static void sides(float[] v, int from, int to, int light) {
		if (from == to) return;
		GLX.gl13MultiTexCoord2f(GLX.lightmapTextureUnit, light & 0xFFFF, light >> 16);
		Tessellator b = Tessellator.INSTANCE;
		b.begin();
		for (int i = from; i < to; i += 8) {
			float s = light == 0xF000F0 ? 1 : Pets.shade(v[i + 5], v[i + 6], v[i + 7]);
			b.color(s, s, s, 1f);
			b.vertex(v[i], v[i + 1], v[i + 2], v[i + 3], v[i + 4]);
		}
		b.end();
	}
}
