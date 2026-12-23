package com.epicstudios.epiclauncher.platform;

import com.epicstudios.epiclauncher.client.mods.EpicLogo;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;

/** The Epic Client logo as a letter of its own font (assets/epiclauncher/font/logo.json), so names keep their place and background. */
public final class LogoText {
	private static final Component LOGO = Component.literal(EpicLogo.SIGN + " ").setStyle(Style.EMPTY.withColor(0xFFFFFF).withFont(new FontDescription.Resource(Identifier.fromNamespaceAndPath("epiclauncher", "logo"))));

	private LogoText() {}

	public static Component before(Component name) { return Component.empty().append(LOGO).append(name); }
}
