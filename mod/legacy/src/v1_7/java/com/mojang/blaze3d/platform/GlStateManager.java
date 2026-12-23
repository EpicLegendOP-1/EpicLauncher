package com.mojang.blaze3d.platform;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

/** Minecraft 1.8 and newer have this class; for 1.7.10 the calls go straight to OpenGL. */
public final class GlStateManager {
	private GlStateManager() {}

	private static void set(int what, boolean on) {
		if (on) GL11.glEnable(what);
		else GL11.glDisable(what);
	}

	public static void enableBlend() { set(GL11.GL_BLEND, true); }

	public static void blendFuncSeparate(int from, int to, int fromAlpha, int toAlpha) { GLX.glBlendFuncSeparate(from, to, fromAlpha, toAlpha); }

	public static void enableDepthTest() { set(GL11.GL_DEPTH_TEST, true); }

	public static void disableDepthTest() { set(GL11.GL_DEPTH_TEST, false); }

	public static void enableAlphaTest() { set(GL11.GL_ALPHA_TEST, true); }

	public static void disableAlphaTest() { set(GL11.GL_ALPHA_TEST, false); }

	public static void enableTexture() { set(GL11.GL_TEXTURE_2D, true); }

	public static void disableTexture() { set(GL11.GL_TEXTURE_2D, false); }

	public static void disableLighting() { set(GL11.GL_LIGHTING, false); }

	public static void enableRescaleNormal() { set(GL12.GL_RESCALE_NORMAL, true); }

	public static void disableRescaleNormal() { set(GL12.GL_RESCALE_NORMAL, false); }

	public static void shadeModel(int mode) { GL11.glShadeModel(mode); }

	public static void bindTexture(int id) { GL11.glBindTexture(GL11.GL_TEXTURE_2D, id); }

	public static void color(float r, float g, float b, float a) { GL11.glColor4f(r, g, b, a); }

	public static void clear(int what) { GL11.glClear(what); }

	public static void pushMatrix() { GL11.glPushMatrix(); }

	public static void popMatrix() { GL11.glPopMatrix(); }

	public static void translate(float x, float y, float z) { GL11.glTranslatef(x, y, z); }

	public static void scale(float x, float y, float z) { GL11.glScalef(x, y, z); }

	/** Newer versions remember the colour and forget it here. */
	public static void clearColor() {}

	public static void depthMask(boolean on) { GL11.glDepthMask(on); }

	public static void disableCull() { set(GL11.GL_CULL_FACE, false); }

	public static void enableCull() { set(GL11.GL_CULL_FACE, true); }

	public static void disableFog() { set(GL11.GL_FOG, false); }

	public static void matrixMode(int mode) { GL11.glMatrixMode(mode); }

	public static void loadIdentity() { GL11.glLoadIdentity(); }

	public static void deleteTexture(int id) { GL11.glDeleteTextures(id); }

	public static void disableBlend() { set(GL11.GL_BLEND, false); }

	public static void viewport(int x, int y, int w, int h) { GL11.glViewport(x, y, w, h); }
}
