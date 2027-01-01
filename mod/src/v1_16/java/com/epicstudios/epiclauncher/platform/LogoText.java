package com.epicstudios.epiclauncher.platform;

import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.client.mixin.TextColorAccessor;
import com.epicstudios.epiclauncher.client.mods.EpicLogo;
import com.epicstudios.epiclauncher.client.mods.Rank;
import com.mojang.blaze3d.font.GlyphProvider;
import com.mojang.blaze3d.font.RawGlyph;
import com.mojang.blaze3d.platform.NativeImage;
import it.unimi.dsi.fastutil.ints.IntSet;
import it.unimi.dsi.fastutil.ints.IntSets;
import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import java.util.Optional;
import java.util.UUID;
import java.util.function.IntFunction;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.font.FontSet;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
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

	/** The name with the logo in front of it, and the player's rank if they have one, which colors the name too. */
	public static Component before(Component name, UUID player, String plain) {
		Rank rank = Modules.LOGO.rank(player);
		if (rank == null) return new TextComponent("").append(LOGO).append(name);
		IntFunction<TextColor> colors = i -> TextColor.fromRgb(rank.colorAt(i, plain));
		int at = Modules.LOGO.nameIn(name.getString(), plain);
		return tag(rank, colors).append(at < 0 ? name : colored(name, at, rank, plain, colors, null, true));
	}

	/** A chat message, with the logo and the rank in front of the name of the player who wrote it, if they have a rank. */
	public static Component chat(Component message) {
		EpicLogo.Writer w = Modules.LOGO.writer(message.getString());
		if (w == null) return message;
		IntFunction<TextColor> colors = i -> TextColor.fromRgb(w.rank.color);
		if (w.rank.glints) {
			Moving moving = (Moving) Modules.LOGO.moving(w, () -> new Moving(w.rank.letters(w.name)));
			colors = i -> moving.letters[i];
		}
		return colored(message, w.at, w.rank, w.name, colors, tag(w.rank, colors), w.colored);
	}

	/** The colors of letters in the chat, which change while they are on the screen. */
	private static final class Moving implements EpicLogo.Colors {
		final TextColor[] letters;

		Moving(int n) {
			letters = new TextColor[n];
			for (int i = 0; i < n; i++) letters[i] = TextColor.fromRgb(0);
		}

		@Override public void set(int letter, int rgb) { ((TextColorAccessor) (Object) letters[letter]).epic$set(rgb); }
	}

	/** The logo and the rank, with a space behind them. */
	private static MutableComponent tag(Rank rank, IntFunction<TextColor> colors) {
		MutableComponent all = new TextComponent("").append(LOGO);
		if (rank.glints) for (int i = 0, end; i < rank.name.length(); i = end) {
			end = rank.name.offsetByCodePoints(i, 1); // a glint needs a color for every letter
			all.append(colored(rank.name.substring(i, end), Style.EMPTY, colors.apply(i)));
		}
		else all.append(colored(rank.name, Style.EMPTY, TextColor.fromRgb(rank.color)));
		return all.append(" ");
	}

	/** The text with other colors for the player's name, which starts at "at", and maybe a tag before it. Everything else in it stays the same. */
	private static Component colored(Component text, int at, Rank rank, String player, IntFunction<TextColor> colors, Component tag, boolean color) {
		MutableComponent all = new TextComponent("");
		int[] done = {0};
		text.visit((style, s) -> {
			int start = at - done[0], from = Math.min(s.length(), Math.max(0, start)), to = Math.min(s.length(), Math.max(0, start + player.length()));
			if (from > 0) all.append(new TextComponent(s.substring(0, from)).setStyle(style));
			if (tag != null && start >= 0 && start < s.length()) all.append(tag);
			if (!color && from < to) all.append(new TextComponent(EpicLogo.codes(s, from) + s.substring(from, to)).setStyle(style));
			else if (!rank.glintsName() && from < to) all.append(colored(s.substring(from, to), style, TextColor.fromRgb(rank.color)));
			else for (int i = from; i < to; i++) all.append(colored(s.substring(i, i + 1), style, colors.apply(rank.name.length() + 1 + i - start)));
			// old color codes go on behind the name
			if (to < s.length()) all.append(new TextComponent(EpicLogo.codes(s, to) + s.substring(to)).setStyle(style));
			done[0] += s.length();
			return Optional.empty();
		}, Style.EMPTY);
		return all;
	}

	private static Component colored(String s, Style style, TextColor color) { return new TextComponent(s).setStyle(style.withColor(color)); }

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
