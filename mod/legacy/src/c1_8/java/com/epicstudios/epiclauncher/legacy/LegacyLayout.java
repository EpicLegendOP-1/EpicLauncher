package com.epicstudios.epiclauncher.legacy;

import com.mojang.blaze3d.platform.GLX;
import org.lwjgl.opengl.GL11;

/** How a block's corner is stored: position, colour, texture, light. */
final class LegacyLayout {
	/** Bytes per corner; the first three numbers are its position. */
	static final int STRIDE = 28;

	private LegacyLayout() {}

	static void pointers() {
		GL11.glVertexPointer(3, GL11.GL_FLOAT, STRIDE, 0);
		GL11.glColorPointer(4, GL11.GL_UNSIGNED_BYTE, STRIDE, 12);
		GL11.glTexCoordPointer(2, GL11.GL_FLOAT, STRIDE, 16);
		GLX.gl13ClientActiveTexture(GLX.lightmapTextureUnit);
		GL11.glTexCoordPointer(2, GL11.GL_SHORT, STRIDE, 24);
		GLX.gl13ClientActiveTexture(GLX.textureUnit);
	}
}
