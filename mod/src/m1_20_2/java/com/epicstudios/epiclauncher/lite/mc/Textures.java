package com.epicstudios.epiclauncher.lite.mc;

import net.minecraft.resources.ResourceLocation;

/** 1.20.2+: the theme ships as normal mod resources (loaded by Fabric API), so nothing to register. */
public final class Textures {
	public static final ResourceLocation LOGO = Compat.id("epiclauncher", "textures/logo.png");

	private Textures() {}

	public static void ensure() {}

	public static void ensureWidgets() {}
}
