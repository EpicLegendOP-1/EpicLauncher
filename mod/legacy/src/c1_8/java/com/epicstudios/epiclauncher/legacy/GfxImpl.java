package com.epicstudios.epiclauncher.legacy;

import com.epicstudios.epiclauncher.Gfx;
import com.epicstudios.epiclauncher.client.mods.CapeArt;
import com.mojang.blaze3d.platform.GlStateManager;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawableHelper;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.DiffuseLighting;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.Window;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import org.lwjgl.opengl.GL11;

/**
 * Gfx for old versions. Flat things are drawn without the depth test, in the order they come;
 * call end() after the last one.
 */
public final class GfxImpl implements Gfx {
	private static final Identifier INVENTORY = new Identifier("textures/gui/container/inventory.png");
	private final MinecraftClient mc = MinecraftClient.getInstance();
	private final TextRenderer font = mc.textRenderer;
	private final int width, height, pixels;
	/** Origin and scale of the matrices, kept here because clipping needs real pixels. */
	private float ox, oy, scale = 1;
	private final List<float[]> saved = new ArrayList<float[]>();
	private final List<int[]> clips = new ArrayList<int[]>();

	public GfxImpl() {
		Window w = new Window(mc);
		width = w.getWidth();
		height = w.getHeight();
		pixels = w.getScaleFactor();
		GlStateManager.disableLighting();
		flat();
	}

	private void flat() {
		GlStateManager.disableDepthTest();
		GlStateManager.enableBlend();
		GlStateManager.blendFuncSeparate(770, 771, 1, 0);
	}

	/** Puts the state back that Minecraft expects. */
	public void end() {
		GlStateManager.enableDepthTest();
		GlStateManager.enableAlphaTest();
		GlStateManager.enableTexture();
		GlStateManager.color(1, 1, 1, 1);
	}

	/** The same state before and after a part of the HUD that is drawn from memory. */
	static void rest() {
		GlStateManager.enableTexture();
		GlStateManager.bindTexture(0);
		GlStateManager.disableLighting();
		GlStateManager.disableDepthTest();
		GlStateManager.depthMask(true);
		GlStateManager.enableAlphaTest();
		GlStateManager.enableBlend();
		GlStateManager.blendFuncSeparate(770, 771, 1, 0);
		GlStateManager.disableRescaleNormal();
		GlStateManager.clearColor();
		GlStateManager.color(1, 1, 1, 1);
	}

	@Override public void fill(int x0, int y0, int x1, int y1, int argb) {
		if (argb >>> 24 != 0) gradient(x0, y0, x1, y1, argb, argb);
	}

	private static void vertex(BufferBuilder b, int x, int y, int c) {
		b.vertex(x, y, 0).color(c >> 16 & 255, c >> 8 & 255, c & 255, c >>> 24).next();
	}

	@Override public void gradient(int x0, int y0, int x1, int y1, int top, int bottom) {
		GlStateManager.disableTexture();
		GlStateManager.disableAlphaTest();
		GlStateManager.shadeModel(GL11.GL_SMOOTH);
		Tessellator t = Tessellator.getInstance();
		BufferBuilder b = t.getBuffer();
		b.begin(GL11.GL_QUADS, VertexFormats.POSITION_COLOR);
		int l = Math.min(x0, x1), r = Math.max(x0, x1), u = Math.min(y0, y1), d = Math.max(y0, y1);
		vertex(b, l, d, bottom);
		vertex(b, r, d, bottom);
		vertex(b, r, u, top);
		vertex(b, l, u, top);
		t.draw();
		GlStateManager.shadeModel(GL11.GL_FLAT);
		GlStateManager.enableAlphaTest();
		GlStateManager.enableTexture();
	}

	@Override public void text(String s, int x, int y, int argb, boolean shadow) {
		if (argb >>> 24 < 4) return; // this Minecraft draws almost invisible text as solid
		GlStateManager.enableBlend();
		font.draw(s, (float) x, (float) y, argb, shadow);
	}

	@Override public int textWidth(String s) { return font.getStringWidth(s); }

	private static void quad(int x, int y, int w, int h, float v0, float v1) { quad(x, y, w, h, 0, 1, v0, v1); }

	private static void quad(int x, int y, int w, int h, float u0, float u1, float v0, float v1) {
		Tessellator t = Tessellator.getInstance();
		BufferBuilder b = t.getBuffer();
		b.begin(GL11.GL_QUADS, VertexFormats.POSITION_TEXTURE);
		b.vertex(x, y + h, 0).texture(u0, v1).next();
		b.vertex(x + w, y + h, 0).texture(u1, v1).next();
		b.vertex(x + w, y, 0).texture(u1, v0).next();
		b.vertex(x, y, 0).texture(u0, v0).next();
		t.draw();
	}

	@Override public void image(String path, int x, int y, int w, int h) { textured(path, x, y, w, h, -1); }

	@Override public void icon(String name, int x, int y, int size, int argb) { textured("textures/icons/" + name + ".png", x, y, size, size, argb); }

	private void textured(String path, int x, int y, int w, int h, int c) {
		if (!Tex.bind(path)) return;
		GlStateManager.enableBlend();
		GlStateManager.disableAlphaTest(); // it would cut off the soft edges
		GlStateManager.color((c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f, (c >>> 24) / 255f);
		quad(x, y, w, h, 0, 1);
		GlStateManager.color(1, 1, 1, 1);
		GlStateManager.enableAlphaTest();
	}

	@Override public void cape(Object texture, int x, int y, int w, int h) {
		GlStateManager.color(1, 1, 1, 1);
		MinecraftClient.getInstance().getTextureManager().bindTexture((Identifier) texture);
		quad(x, y, w, h, CapeArt.U0, CapeArt.U1, CapeArt.V0, CapeArt.V1);
	}

	@Override public void preview(int x, int y, int w, int h) {
		if (Tex.bindPreview()) quad(x, y, w, h, 0, 1);
	}

	@Override public void push(float x, float y, float s) {
		saved.add(new float[] {ox, oy, scale});
		ox += x * scale;
		oy += y * scale;
		scale *= s;
		GlStateManager.pushMatrix();
		GlStateManager.translate(x, y, 0);
		GlStateManager.scale(s, s, 1);
	}

	@Override public void pop() {
		float[] f = saved.remove(saved.size() - 1);
		ox = f[0];
		oy = f[1];
		scale = f[2];
		GlStateManager.popMatrix();
	}

	@Override public void item(Object stack, int x, int y) {
		if (stack == null) return;
		GlStateManager.enableDepthTest();
		GlStateManager.enableRescaleNormal();
		DiffuseLighting.enable();
		Old.drawItem((ItemStack) stack, x, y);
		DiffuseLighting.disable();
		GlStateManager.disableRescaleNormal();
		GlStateManager.disableLighting();
		GlStateManager.color(1, 1, 1, 1);
		flat();
	}

	@Override public void itemBar(Object stack, int x, int y) {
		if (stack == null) return;
		mc.getItemRenderer().renderGuiItemOverlay(font, (ItemStack) stack, x, y);
		GlStateManager.disableLighting();
		flat();
	}

	@Override public void effect(Object effect, int x, int y) {
		StatusEffect e = (StatusEffect) effect;
		if (!e.hasIcon()) return;
		mc.getTextureManager().bindTexture(INVENTORY);
		GlStateManager.enableBlend();
		GlStateManager.color(1, 1, 1, 1);
		int i = e.getIconLevel();
		DrawableHelper.drawTexture(x, y, i % 8 * 18, 198 + i / 8 * 18, 18, 18, 256, 256);
	}

	@Override public void clip(int x0, int y0, int x1, int y1) {
		int[] c = {px(ox + x0 * scale), px(oy + y0 * scale), px(ox + x1 * scale), px(oy + y1 * scale)};
		if (!clips.isEmpty()) {
			int[] o = clips.get(clips.size() - 1);
			c = new int[] {Math.max(c[0], o[0]), Math.max(c[1], o[1]), Math.min(c[2], o[2]), Math.min(c[3], o[3])};
		}
		clips.add(c);
		scissor(c);
	}

	private int px(float gui) { return Math.round(gui * pixels); }

	private void scissor(int[] c) {
		GL11.glEnable(GL11.GL_SCISSOR_TEST);
		GL11.glScissor(c[0], mc.height - c[3], Math.max(0, c[2] - c[0]), Math.max(0, c[3] - c[1]));
	}

	@Override public void endClip() {
		clips.remove(clips.size() - 1);
		if (clips.isEmpty()) GL11.glDisable(GL11.GL_SCISSOR_TEST);
		else scissor(clips.get(clips.size() - 1));
	}

	@Override public void layer() {
		// items write depth; start fresh so later items are not hidden behind earlier ones
		GlStateManager.clear(GL11.GL_DEPTH_BUFFER_BIT);
	}

	@Override public int width() { return width; }

	@Override public int height() { return height; }
}
