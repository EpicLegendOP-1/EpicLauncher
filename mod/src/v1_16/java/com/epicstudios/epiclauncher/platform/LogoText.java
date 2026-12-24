package com.epicstudios.epiclauncher.platform;

import com.epicstudios.epiclauncher.client.mods.EpicLogo;
import com.mojang.blaze3d.font.GlyphProvider;
import com.mojang.blaze3d.font.RawGlyph;
import com.mojang.blaze3d.platform.NativeImage;
import it.unimi.dsi.fastutil.ints.IntSet;
import it.unimi.dsi.fastutil.ints.IntSets;
import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.font.FontSet;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.ResourceLocation;

/** The Epic Client logo as a letter of its own font, made by hand, because Minecraft only finds a mod's font files with Fabric API. */
public final class LogoText {
	public static final ResourceLocation FONT = new ResourceLocation("epiclauncher", "logo");
	private static final Component LOGO = new TextComponent(String.valueOf(EpicLogo.SIGN)).setStyle(Style.EMPTY.withColor(TextColor.fromRgb(0xFFFFFF)).withFont(FONT));
	private static FontSet font;

	private LogoText() {}

	public static Component before(Component name) { return new TextComponent("").append(LOGO).append(name); }

	public static FontSet font() {
		if (font == null) {
			font = new FontSet(Minecraft.getInstance().getTextureManager(), FONT);
			font.reload(Collections.singletonList(new Letter()));
		}
		return font;
	}

	private static final class Letter implements GlyphProvider, RawGlyph {
		private final NativeImage image;

		Letter() {
			try (InputStream in = LogoText.class.getResourceAsStream("/assets/epiclauncher/" + EpicLogo.PICTURE)) {
				image = NativeImage.read(in);
			} catch (IOException e) {
				throw new IllegalStateException(e);
			}
		}

		@Override public RawGlyph getGlyph(int c) { return c == EpicLogo.SIGN ? this : null; }

		@Override public IntSet getSupportedGlyphs() { return IntSets.singleton(EpicLogo.SIGN); }

		@Override public int getPixelWidth() { return image.getWidth(); }

		@Override public int getPixelHeight() { return image.getHeight(); }

		@Override public void upload(int x, int y) { image.upload(0, x, y, 0, 0, image.getWidth(), image.getHeight(), false, false); }

		@Override public boolean isColored() { return true; }

		@Override public float getOversample() { return (float) image.getHeight() / EpicLogo.SIZE; }

		@Override public float getAdvance() { return EpicLogo.ADVANCE; }

		/** Letters start at 3, and the logo one row above them. */
		@Override public float getBearingY() { return 2; }
	}
}
