package com.epicstudios.epiclauncher.platform;

import net.minecraft.resources.ResourceLocation;
import com.epicstudios.epiclauncher.Gfx;
import com.epicstudios.epiclauncher.client.mods.CapeArt;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiComponent;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.opengl.GL11;

/** Gfx for Minecraft 1.16. It moves OpenGL's own matrix, because items ignore the PoseStack in this version. */
public final class GfxImpl implements Gfx {
	private final Minecraft mc = Minecraft.getInstance();
	private final Font font = mc.font;
	private final int width = mc.getWindow().getGuiScaledWidth(), height = mc.getWindow().getGuiScaledHeight();
	private final double pixels = mc.getWindow().getGuiScale();
	/** Origin and scale of the matrices, kept here because clipping needs real pixels. */
	private float ox, oy, scale = 1;
	private final List<float[]> saved = new ArrayList<>();
	private final List<int[]> clips = new ArrayList<>();

	public GfxImpl() {
		RenderSystem.disableLighting();
		flat();
	}

	private static void flat() {
		RenderSystem.disableDepthTest();
		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
	}

	/** Puts the state back that Minecraft expects. */
	public void end() {
		RenderSystem.enableDepthTest();
		RenderSystem.enableAlphaTest();
		RenderSystem.enableTexture();
		RenderSystem.color4f(1, 1, 1, 1);
	}

	@Override public void fill(int x0, int y0, int x1, int y1, int argb) {
		if (argb >>> 24 != 0) gradient(x0, y0, x1, y1, argb, argb);
	}

	private static void vertex(BufferBuilder b, int x, int y, int c) {
		b.vertex(x, y, 0).color(c >> 16 & 255, c >> 8 & 255, c & 255, c >>> 24).endVertex();
	}

	@Override public void gradient(int x0, int y0, int x1, int y1, int top, int bottom) {
		RenderSystem.disableTexture();
		RenderSystem.disableAlphaTest();
		RenderSystem.enableBlend();
		RenderSystem.shadeModel(GL11.GL_SMOOTH);
		Tesselator t = Tesselator.getInstance();
		BufferBuilder b = t.getBuilder();
		b.begin(GL11.GL_QUADS, DefaultVertexFormat.POSITION_COLOR);
		int l = Math.min(x0, x1), r = Math.max(x0, x1), u = Math.min(y0, y1), d = Math.max(y0, y1);
		vertex(b, l, d, bottom);
		vertex(b, r, d, bottom);
		vertex(b, r, u, top);
		vertex(b, l, u, top);
		t.end();
		RenderSystem.shadeModel(GL11.GL_FLAT);
		RenderSystem.enableAlphaTest();
		RenderSystem.enableTexture();
	}

	@Override public void text(String s, int x, int y, int argb, boolean shadow) {
		if (argb >>> 24 < 4) return; // this Minecraft draws almost invisible text as solid
		RenderSystem.enableBlend();
		if (shadow) font.drawShadow(new PoseStack(), s, x, y, argb);
		else font.draw(new PoseStack(), s, x, y, argb);
	}

	@Override public int textWidth(String s) { return font.width(s); }

	private static void quad(int x, int y, int w, int h, float v0, float v1) { quad(x, y, w, h, 0, 1, v0, v1); }

	private static void quad(int x, int y, int w, int h, float u0, float u1, float v0, float v1) {
		Tesselator t = Tesselator.getInstance();
		BufferBuilder b = t.getBuilder();
		b.begin(GL11.GL_QUADS, DefaultVertexFormat.POSITION_TEX);
		b.vertex(x, y + h, 0).uv(u0, v1).endVertex();
		b.vertex(x + w, y + h, 0).uv(u1, v1).endVertex();
		b.vertex(x + w, y, 0).uv(u1, v0).endVertex();
		b.vertex(x, y, 0).uv(u0, v0).endVertex();
		t.end();
	}

	@Override public void image(String path, int x, int y, int w, int h) { textured(path, x, y, w, h, -1); }

	@Override public void icon(String name, int x, int y, int size, int argb) { textured("textures/icons/" + name + ".png", x, y, size, size, argb); }

	private void textured(String path, int x, int y, int w, int h, int c) {
		if (!Tex.bind(path)) return;
		RenderSystem.enableBlend();
		RenderSystem.disableAlphaTest(); // it would cut off the soft edges
		RenderSystem.color4f((c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f, (c >>> 24) / 255f);
		quad(x, y, w, h, 0, 1);
		RenderSystem.color4f(1, 1, 1, 1);
		RenderSystem.enableAlphaTest();
	}

	@Override public void cape(Object texture, int x, int y, int w, int h) {
		RenderSystem.color4f(1, 1, 1, 1);
		Minecraft.getInstance().getTextureManager().bind((ResourceLocation) texture);
		quad(x, y, w, h, CapeArt.U0, CapeArt.U1, CapeArt.V0, CapeArt.V1);
	}

	@Override public void preview(int x, int y, int w, int h) {
		RenderSystem.color4f(1, 1, 1, 1);
		if (Tex.bindPreview()) quad(x, y, w, h, 0, 1);
	}

	@Override public void push(float x, float y, float s) {
		saved.add(new float[] {ox, oy, scale});
		ox += x * scale;
		oy += y * scale;
		scale *= s;
		RenderSystem.pushMatrix();
		RenderSystem.translatef(x, y, 0);
		RenderSystem.scalef(s, s, 1);
	}

	@Override public void pop() {
		float[] f = saved.remove(saved.size() - 1);
		ox = f[0];
		oy = f[1];
		scale = f[2];
		RenderSystem.popMatrix();
	}

	@Override public void item(Object stack, int x, int y) {
		if (stack == null) return;
		RenderSystem.enableDepthTest();
		mc.getItemRenderer().renderAndDecorateItem((ItemStack) stack, x, y);
		RenderSystem.disableLighting();
		RenderSystem.color4f(1, 1, 1, 1);
		flat();
	}

	@Override public void itemBar(Object stack, int x, int y) {
		if (stack == null) return;
		mc.getItemRenderer().renderGuiItemDecorations(font, (ItemStack) stack, x, y);
		RenderSystem.disableLighting();
		flat();
	}

	@Override public void effect(Object effect, int x, int y) {
		TextureAtlasSprite s = mc.getMobEffectTextures().get((MobEffect) effect);
		mc.getTextureManager().bind(s.atlas().location());
		RenderSystem.enableBlend();
		RenderSystem.color4f(1, 1, 1, 1);
		GuiComponent.blit(new PoseStack(), x, y, 0, 18, 18, s);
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

	private int px(float gui) { return (int) Math.round(gui * pixels); }

	private void scissor(int[] c) {
		RenderSystem.enableScissor(c[0], mc.getWindow().getHeight() - c[3], Math.max(0, c[2] - c[0]), Math.max(0, c[3] - c[1]));
	}

	@Override public void endClip() {
		clips.remove(clips.size() - 1);
		if (clips.isEmpty()) RenderSystem.disableScissor();
		else scissor(clips.get(clips.size() - 1));
	}

	/** Items are drawn high above everything else; without their depth the next things cover them. */
	@Override public void layer() { RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX); }

	@Override public int width() { return width; }

	@Override public int height() { return height; }

	/** Draws a whole Minecraft screen, as if the mouse was at that point. */
	public void screen(Screen s, int mouseX, int mouseY) {
		end();
		s.render(new PoseStack(), mouseX, mouseY, 0);
		RenderSystem.disableLighting();
		flat();
	}
}
