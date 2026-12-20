package com.epicstudios.epiclauncher.lite.mc;

import net.minecraft.resources.ResourceLocation;

final class ID {
	private ID() {}
	static ResourceLocation make(String ns, String path) { return ResourceLocation.fromNamespaceAndPath(ns, path); }
}
