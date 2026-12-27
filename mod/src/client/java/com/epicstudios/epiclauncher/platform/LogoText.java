package com.epicstudios.epiclauncher.platform;

import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.client.mods.EpicLogo;
import com.epicstudios.epiclauncher.client.mods.Rank;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;

/** The Epic Client logo as a letter of its own font (assets/epiclauncher/font/logo.json), so names keep their place and background. */
public final class LogoText {
	private static final Component LOGO = Component.literal(EpicLogo.SIGN + " ").setStyle(Style.EMPTY.withColor(0xFFFFFF).withFont(new FontDescription.Resource(Identifier.fromNamespaceAndPath("epiclauncher", "logo"))));

	private LogoText() {}

	/** The name with the logo in front of it, and the player's rank if they have one, which colors the name too. */
	public static Component before(Component name, UUID player, String plain) {
		MutableComponent all = Component.empty().append(LOGO);
		Rank rank = Modules.LOGO.rank(player);
		if (rank == null) return all.append(name);
		if (rank.glints) for (int i = 0, end; i < rank.name.length(); i = end) {
			end = rank.name.offsetByCodePoints(i, 1); // a glint needs a color for every letter
			all.append(colored(rank.name.substring(i, end), Style.EMPTY, rank.colorAt(i, plain)));
		}
		else all.append(colored(rank.name, Style.EMPTY, rank.color));
		int at = Modules.LOGO.nameIn(name.getString(), plain);
		return all.append(" ").append(at < 0 ? name : colored(name, at, rank, plain));
	}

	/** The text with other colors for the player's name, which starts at "at". Everything else in it stays the same. */
	private static Component colored(Component text, int at, Rank rank, String player) {
		MutableComponent all = Component.empty();
		int[] done = {0};
		text.visit((style, s) -> {
			int from = Math.min(s.length(), Math.max(0, at - done[0])), to = Math.min(s.length(), Math.max(0, at + player.length() - done[0]));
			if (from > 0) all.append(Component.literal(s.substring(0, from)).setStyle(style));
			if (!rank.glintsName() && from < to) all.append(colored(s.substring(from, to), style, rank.color));
			else for (int i = from; i < to; i++) all.append(colored(s.substring(i, i + 1), style, rank.nameColorAt(done[0] + i - at, player)));
			if (to < s.length()) all.append(Component.literal(s.substring(to)).setStyle(style));
			done[0] += s.length();
			return Optional.empty();
		}, Style.EMPTY);
		return all;
	}

	private static Component colored(String s, Style style, int color) { return Component.literal(s).setStyle(style.withColor(color)); }
}
