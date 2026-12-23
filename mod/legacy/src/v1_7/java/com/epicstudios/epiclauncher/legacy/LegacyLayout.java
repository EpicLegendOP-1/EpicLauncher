package com.epicstudios.epiclauncher.legacy;

import com.mojang.blaze3d.platform.GLX;
import org.lwjgl.opengl.GL11;

/** How a block's corner is stored: position, texture, colour, normal, light. */
final class LegacyLayout {
	/** Bytes per corner; the first three numbers are its position. */
	static final int STRIDE = 32;

	private LegacyLayout() {}

	static void pointers() {
		GL11.glVertexPointer(3, GL11.GL_FLOAT, STRIDE, 0);
		GL11.glColorPointer(4, GL11.GL_UNSIGNED_BYTE, STRIDE, 20);
		GL11.glTexCoordPointer(2, GL11.GL_FLOAT, STRIDE, 12);
		GLX.gl13ClientActiveTexture(GLX.lightmapTextureUnit);
		GL11.glTexCoordPointer(2, GL11.GL_SHORT, STRIDE, 28);
		GLX.gl13ClientActiveTexture(GLX.textureUnit);
	}
}
