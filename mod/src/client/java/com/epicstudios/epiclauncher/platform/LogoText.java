package com.epicstudios.epiclauncher.platform;

import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.client.mods.EpicLogo;
import com.epicstudios.epiclauncher.client.mods.Rank;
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

	/** The name with the logo in front of it, and the player's rank if they have one. */
	public static Component before(Component name, UUID player) {
		MutableComponent all = Component.empty().append(LOGO);
		Rank rank = Modules.LOGO.rank(player);
		if (rank != null) all.append(Component.literal(rank.name + " ").setStyle(Style.EMPTY.withColor(rank.color)));
		return all.append(name);
	}
}
