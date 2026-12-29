package com.epicstudios.epiclauncher.platform;

import net.minecraft.client.gui.screens.Screen;
import com.epicstudios.epiclauncher.Gfx;
import com.epicstudios.epiclauncher.client.mods.CapeArt;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;

/** Gfx for Minecraft 1.21 and 1.21.1 (GuiGraphics). */
public final class GfxImpl implements Gfx {
	private final GuiGraphics g;
	private final Font font = Minecraft.getInstance().font;

	public GfxImpl(GuiGraphics g) {
		this.g = g;
	}

	@Override public void fill(int x0, int y0, int x1, int y1, int argb) { g.fill(x0, y0, x1, y1, argb); }

	@Override public void gradient(int x0, int y0, int x1, int y1, int top, int bottom) { g.fillGradient(x0, y0, x1, y1, top, bottom); }

	@Override public void text(String s, int x, int y, int argb, boolean shadow) { g.drawString(font, s, x, y, argb, shadow); }

	@Override public int textWidth(String s) { return font.width(s); }

	@Override public void image(String path, int x, int y, int w, int h) {
		blit(g, ResourceLocation.fromNamespaceAndPath("epiclauncher", path), x, y, w, h, -1);
	}

	/** A whole picture, coloured. */
	static void blit(GuiGraphics g, ResourceLocation id, int x, int y, int w, int h, int argb) {
		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		RenderSystem.setShaderColor((argb >> 16 & 255) / 255f, (argb >> 8 & 255) / 255f, (argb & 255) / 255f, (argb >>> 24) / 255f);
		g.blit(id, x, y, w, h, 0f, 0f, 1, 1, 1, 1);
		RenderSystem.setShaderColor(1, 1, 1, 1);
	}

	private static final Map<String, ResourceLocation> ICONS = new HashMap<>();

	@Override public void icon(String name, int x, int y, int size, int argb) {
		ResourceLocation id = ICONS.computeIfAbsent(name, n -> ResourceLocation.fromNamespaceAndPath("epiclauncher", "textures/icons/" + n + ".png"));
		blit(g, id, x, y, size, size, argb);
	}

	@Override public void cape(Object texture, int x, int y, int w, int h) { g.blit(Capes.id(texture), x, y, w, h, CapeArt.U0 * CapeArt.W, CapeArt.V0 * CapeArt.H, 40, 64, CapeArt.W, CapeArt.H); }

	@Override public void preview(int x, int y, int w, int h) { Preview.draw(g, x, y, w, h); }

	@Override public void push(float x, float y, float scale) {
		g.pose().pushPose();
		g.pose().translate(x, y, 0);
		g.pose().scale(scale, scale, 1);
	}

	@Override public void pop() { g.pose().popPose(); }

	@Override public void item(Object stack, int x, int y) { g.renderItem((ItemStack) stack, x, y); }

	@Override public void itemBar(Object stack, int x, int y) { g.renderItemDecorations(font, (ItemStack) stack, x, y); }

	@SuppressWarnings("unchecked")
	@Override public void effect(Object effect, int x, int y) {
		RenderSystem.enableBlend();
		g.blit(x, y, 0, 18, 18, Minecraft.getInstance().getMobEffectTextures().get((Holder<MobEffect>) effect));
	}

	/** Clipping ignores the current position and scale in this version, so they are added here. */
	@Override public void clip(int x0, int y0, int x1, int y1) {
		Matrix4f m = g.pose().last().pose();
		g.enableScissor((int) Math.floor(x0 * m.m00() + m.m30()), (int) Math.floor(y0 * m.m11() + m.m31()), (int) Math.ceil(x1 * m.m00() + m.m30()), (int) Math.ceil(y1 * m.m11() + m.m31()));
	}

	@Override public void endClip() { g.disableScissor(); }

	/** Items are drawn high above everything else; without their depth the next things cover them. */
	@Override public void layer() {
		g.flush();
		RenderSystem.clear(256, Minecraft.ON_OSX);
	}

	@Override public int width() { return g.guiWidth(); }

	@Override public int height() { return g.guiHeight(); }

	/** Draws a whole Minecraft screen, as if the mouse was at that point. */
	public void screen(Screen s, int mouseX, int mouseY) { s.renderWithTooltip(g, mouseX, mouseY, 0); }
}
