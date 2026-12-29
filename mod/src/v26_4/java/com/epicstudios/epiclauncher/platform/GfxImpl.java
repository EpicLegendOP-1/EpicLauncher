package com.epicstudios.epiclauncher.platform;

import com.epicstudios.epiclauncher.client.mixin.overlay.GuiStateAccessor;
import net.minecraft.client.gui.screens.Screen;
import com.epicstudios.epiclauncher.Gfx;
import com.epicstudios.epiclauncher.client.mods.CapeArt;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.ItemStack;

/** Gfx for Minecraft 26.x (GuiGraphicsExtractor). */
public final class GfxImpl implements Gfx {
	private final GuiGraphicsExtractor g;
	private final Font font = Minecraft.getInstance().font;

	public GfxImpl(GuiGraphicsExtractor g) {
		this.g = g;
	}

	@Override public void fill(int x0, int y0, int x1, int y1, int argb) { g.fill(x0, y0, x1, y1, argb); }

	@Override public void gradient(int x0, int y0, int x1, int y1, int top, int bottom) { g.fillGradient(x0, y0, x1, y1, top, bottom); }

	@Override public void text(String s, int x, int y, int argb, boolean shadow) { g.text(font, s, x, y, argb, shadow); }

	@Override public int textWidth(String s) { return font.width(s); }

	@Override public void image(String path, int x, int y, int w, int h) {
		g.blit(Identifier.fromNamespaceAndPath("epiclauncher", path), x, y, x + w, y + h, 0f, 1f, 0f, 1f);
	}

	private static final Map<String, Identifier> ICONS = new HashMap<>();

	@Override public void icon(String name, int x, int y, int size, int argb) {
		Identifier id = ICONS.computeIfAbsent(name, n -> Identifier.fromNamespaceAndPath("epiclauncher", "textures/icons/" + n + ".png"));
		g.blit(GuiPipeline.TEXTURED, id, x, y, 0f, 0f, size, size, 64, 64, 64, 64, argb);
	}

	@Override public void cape(Object texture, int x, int y, int w, int h) {
		g.blit(Capes.id(texture), x, y, x + w, y + h, CapeArt.U0, CapeArt.U1, CapeArt.V0, CapeArt.V1);
	}

	@Override public void preview(int x, int y, int w, int h) { Preview.draw(g, x, y, w, h); }

	@Override public void push(float x, float y, float scale) {
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(scale, scale);
	}

	@Override public void pop() { g.pose().popMatrix(); }

	@Override public void item(Object stack, int x, int y) { g.item((ItemStack) stack, x, y); }

	@Override public void itemBar(Object stack, int x, int y) { g.itemDecorations(font, (ItemStack) stack, x, y); }

	@SuppressWarnings("unchecked")
	@Override public void effect(Object effect, int x, int y) {
		g.blitSprite(GuiPipeline.TEXTURED, Hud.getMobEffectSprite((Holder<MobEffect>) effect), x, y, 18, 18);
	}

	@Override public void clip(int x0, int y0, int x1, int y1) { g.enableScissor(x0, y0, x1, y1); }

	@Override public void endClip() { g.disableScissor(); }

	@Override public void layer() { g.nextStratum(); }

	@Override public int width() { return g.guiWidth(); }

	@Override public int height() { return g.guiHeight(); }

	/** Draws a whole Minecraft screen, as if the mouse was at that point. */
	public void screen(Screen s, int mouseX, int mouseY) { s.extractRenderStateWithTooltipAndSubtitles(new GuiGraphicsExtractor(Minecraft.getInstance(), ((GuiStateAccessor) g).epic$state(), mouseX, mouseY)); }
}
