package com.epicstudios.epiclauncher.platform;

import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.client.mixin.TextColorAccessor;
import com.epicstudios.epiclauncher.client.mods.EpicLogo;
import com.epicstudios.epiclauncher.client.mods.Rank;
import java.util.UUID;
import java.util.function.IntFunction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.Identifier;

/** The Epic Client logo as a letter of its own font (assets/epiclauncher/font/logo.json), so names keep their place and background. */
public final class LogoText {
	private static final Component LOGO = Component.literal(EpicLogo.SIGN + " ").setStyle(Style.EMPTY.withColor(0xFFFFFF).withFont(new FontDescription.Resource(Identifier.fromNamespaceAndPath("epiclauncher", "logo"))));

	private LogoText() {}

	/** The name with the logo in front of it, and the player's rank if they have one, which colors the name too. */
	public static Component before(Component name, UUID player, String plain) {
		Rank rank = Modules.LOGO.rank(player);
		if (rank == null) return Component.empty().append(LOGO).append(name);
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
		MutableComponent all = Component.empty().append(LOGO);
		if (rank.glints) for (int i = 0, end; i < rank.name.length(); i = end) {
			end = rank.name.offsetByCodePoints(i, 1); // a glint needs a color for every letter
			all.append(colored(rank.name.substring(i, end), Style.EMPTY, colors.apply(i)));
		}
		else all.append(colored(rank.name, Style.EMPTY, TextColor.fromRgb(rank.color)));
		return all.append(" ");
	}

	/** The text with other colors for the player's name, which starts at "at", and maybe a tag before it. Everything else in it stays the same. */
	private static Component colored(Component text, int at, Rank rank, String player, IntFunction<TextColor> colors, Component tag, boolean color) {
		MutableComponent all = Component.empty();
		int[] done = {0};
		Platform.parts(text, (style, s) -> {
			int start = at - done[0], from = Math.min(s.length(), Math.max(0, start)), to = Math.min(s.length(), Math.max(0, start + player.length()));
			if (from > 0) all.append(Component.literal(s.substring(0, from)).setStyle(style));
			if (tag != null && start >= 0 && start < s.length()) all.append(tag);
			if (!color && from < to) all.append(Component.literal(EpicLogo.codes(s, from) + s.substring(from, to)).setStyle(style));
			else if (!rank.glintsName() && from < to) all.append(colored(s.substring(from, to), style, TextColor.fromRgb(rank.color)));
			else for (int i = from; i < to; i++) all.append(colored(s.substring(i, i + 1), style, colors.apply(rank.name.length() + 1 + i - start)));
			// old color codes go on behind the name
			if (to < s.length()) all.append(Component.literal(EpicLogo.codes(s, to) + s.substring(to)).setStyle(style));
			done[0] += s.length();
		});
		return all;
	}

	private static Component colored(String s, Style style, TextColor color) { return Component.literal(s).setStyle(style.withColor(color)); }
}
