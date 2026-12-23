package com.epicstudios.epiclauncher.legacy;

import org.lwjgl.opengl.GL11;

/**
 * Minecraft's 3D clouds. The game builds all their faces again every frame, twice; here they stay on the
 * graphics card and only move, until other clouds come into view or their colour changes.
 */
public final class Clouds {
	private static final float TEXEL = 1 / 256f, EDGE = 9.765625E-4f;
	private static int list;
	private static long key = -1;

	private Clouds() {}

	/**
	 * Draws them with the cloud texture and blending already on.
	 * x and z: camera position in clouds (12 blocks), y: height of the clouds above the camera.
	 */
	public static void draw(double x, float y, double z, float r, float g, float b) {
		x -= Math.floor(x / 2048) * 2048;
		z -= Math.floor(z / 2048) * 2048;
		int cx = (int) Math.floor(x), cz = (int) Math.floor(z);
		boolean below = y > -5, above = y <= 5;
		int colour = Math.round(r * 255) << 16 | Math.round(g * 255) << 8 | Math.round(b * 255);
		long k = (long) (cx & 255) << 40 | (long) (cz & 255) << 32 | colour | (below ? 1 << 30 : 0) | (above ? 1 << 29 : 0);
		if (list == 0) list = GL11.glGenLists(1);
		if (k != key) {
			key = k;
			GL11.glNewList(list, GL11.GL_COMPILE);
			build((cx & 255) * TEXEL, (cz & 255) * TEXEL, r, g, b, below, above);
			GL11.glEndList();
		}
		GL11.glPushMatrix();
		GL11.glScalef(12, 1, 12);
		GL11.glTranslatef((float) (cx - x), y, (float) (cz - z));
		// first only their depth, so that no cloud shows through another
		GL11.glColorMask(false, false, false, false);
		GL11.glCallList(list);
		GL11.glColorMask(true, true, true, true);
		GL11.glCallList(list);
		GL11.glPopMatrix();
	}

	private static void vertex(float x, float y, float z, float u, float v) {
		GL11.glTexCoord2f(u, v);
		GL11.glVertex3f(x, y, z);
	}

	private static void build(float u0, float v0, float r, float g, float b, boolean below, boolean above) {
		GL11.glBegin(GL11.GL_QUADS);
		for (int i = -3; i <= 4; i++) for (int j = -3; j <= 4; j++) {
			float x = i * 8, z = j * 8, u = x * TEXEL + u0, v = z * TEXEL + v0, w = 8 * TEXEL;
			if (below) {
				GL11.glColor4f(r * 0.7f, g * 0.7f, b * 0.7f, 0.8f);
				vertex(x, 0, z + 8, u, v + w);
				vertex(x + 8, 0, z + 8, u + w, v + w);
				vertex(x + 8, 0, z, u + w, v);
				vertex(x, 0, z, u, v);
			}
			if (above) {
				GL11.glColor4f(r, g, b, 0.8f);
				vertex(x, 4 - EDGE, z + 8, u, v + w);
				vertex(x + 8, 4 - EDGE, z + 8, u + w, v + w);
				vertex(x + 8, 4 - EDGE, z, u + w, v);
				vertex(x, 4 - EDGE, z, u, v);
			}
			GL11.glColor4f(r * 0.9f, g * 0.9f, b * 0.9f, 0.8f);
			for (int side = 0; side < 2; side++) {
				if (side == 0 ? i <= -1 : i > 1) continue;
				for (int n = 0; n < 8; n++) {
					float at = x + n + (side == 0 ? 0 : 1 - EDGE), t = u + (n + 0.5f) * TEXEL;
					vertex(at, 0, z + 8, t, v + w);
					vertex(at, 4, z + 8, t, v + w);
					vertex(at, 4, z, t, v);
					vertex(at, 0, z, t, v);
				}
			}
			GL11.glColor4f(r * 0.8f, g * 0.8f, b * 0.8f, 0.8f);
			for (int side = 0; side < 2; side++) {
				if (side == 0 ? j <= -1 : j > 1) continue;
				for (int n = 0; n < 8; n++) {
					float at = z + n + (side == 0 ? 0 : 1 - EDGE), t = v + (n + 0.5f) * TEXEL;
					vertex(x, 4, at, u, t);
					vertex(x + 8, 4, at, u + w, t);
					vertex(x + 8, 0, at, u + w, t);
					vertex(x, 0, at, u, t);
				}
			}
		}
		GL11.glEnd();
	}
}
