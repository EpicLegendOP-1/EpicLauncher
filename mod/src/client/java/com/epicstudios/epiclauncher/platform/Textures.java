package com.epicstudios.epiclauncher.platform;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/** Textures the mods paint themselves. */
final class Textures {
	private Textures() {}

	static void add(Identifier id, NativeImage image) { Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(id::toString, image)); }

	static void remove(Identifier id) { Minecraft.getInstance().getTextureManager().release(id); }
}
