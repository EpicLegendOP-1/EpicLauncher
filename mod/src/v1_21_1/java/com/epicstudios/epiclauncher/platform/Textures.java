package com.epicstudios.epiclauncher.platform;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

/** Textures the mods paint themselves. */
final class Textures {
	private Textures() {}

	static void add(ResourceLocation id, NativeImage image) { Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(image)); }

	static void remove(ResourceLocation id) { Minecraft.getInstance().getTextureManager().release(id); }
}
