package com.epicstudios.epiclauncher.legacy;

import com.mojang.blaze3d.platform.GLX;
import org.lwjgl.opengl.GL11;

/** How a block's corner is stored: position, colour, texture, light. */
final class LegacyLayout {
	private LegacyLayout() {}

	static void pointers() {
		GL11.glVertexPointer(3, GL11.GL_FLOAT, 28, 0);
		GL11.glColorPointer(4, GL11.GL_UNSIGNED_BYTE, 28, 12);
		GL11.glTexCoordPointer(2, GL11.GL_FLOAT, 28, 16);
		GLX.gl13ClientActiveTexture(GLX.lightmapTextureUnit);
		GL11.glTexCoordPointer(2, GL11.GL_SHORT, 28, 24);
		GLX.gl13ClientActiveTexture(GLX.textureUnit);
	}
}
