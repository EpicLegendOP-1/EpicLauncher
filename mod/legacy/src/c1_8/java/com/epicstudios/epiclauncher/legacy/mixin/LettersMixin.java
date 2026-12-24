package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.legacy.Letters;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.texture.TextureManager;
import net.minecraft.util.Identifier;
import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Collects the letters of a text and draws them together. */
@Mixin(TextRenderer.class)
public class LettersMixin {
	private static final String TEXT = "draw(Ljava/lang/String;FFIZ)I", LAYER = "drawLayer(Ljava/lang/String;FFIZ)I", LETTERS = "draw(Ljava/lang/String;Z)V";

	@Inject(method = {TEXT, LAYER}, at = @At("HEAD"))
	private void epic$begin(String s, float x, float y, int color, boolean shadow, CallbackInfoReturnable<Integer> cir) { Letters.begin(); }

	@Inject(method = {TEXT, LAYER}, at = @At("RETURN"))
	private void epic$end(String s, float x, float y, int color, boolean shadow, CallbackInfoReturnable<Integer> cir) { Letters.end(); }

	@Redirect(method = {LAYER, LETTERS}, at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/platform/GlStateManager;color(FFFF)V"))
	private void epic$colour(float r, float g, float b, float a) { Letters.colour(r, g, b, a); }

	/** Lines through and under the text have no picture. */
	@Inject(method = LETTERS, at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/platform/GlStateManager;disableTexture()V"))
	private void epic$line(String s, boolean shadow, CallbackInfo ci) { Letters.flush(); }

	@Redirect(method = {"drawLayerNormal", "bindPageTexture"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/texture/TextureManager;bindTexture(Lnet/minecraft/util/Identifier;)V"))
	private void epic$picture(TextureManager textures, Identifier id) { Letters.picture(textures, id); }

	@Redirect(method = {"drawLayerNormal", "drawLayerUnicode"}, at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL11;glBegin(I)V", remap = false))
	private void epic$first(int kind) {
		if (!Letters.on()) GL11.glBegin(kind);
	}

	@Redirect(method = {"drawLayerNormal", "drawLayerUnicode"}, at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL11;glTexCoord2f(FF)V", remap = false))
	private void epic$texture(float u, float v) {
		if (Letters.on()) Letters.texture(u, v);
		else GL11.glTexCoord2f(u, v);
	}

	@Redirect(method = {"drawLayerNormal", "drawLayerUnicode"}, at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL11;glVertex3f(FFF)V", remap = false))
	private void epic$corner(float x, float y, float z) {
		if (Letters.on()) Letters.corner(x, y);
		else GL11.glVertex3f(x, y, z);
	}

	@Redirect(method = {"drawLayerNormal", "drawLayerUnicode"}, at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL11;glEnd()V", remap = false))
	private void epic$last() {
		if (!Letters.on()) GL11.glEnd();
	}

	@Redirect(method = {"drawLayer(CZ)F", LETTERS, "getCharWidth"}, at = @At(value = "INVOKE", target = "Ljava/lang/String;indexOf(I)I", remap = false))
	private int epic$find(String s, int c) { return Letters.find(s, c); }
}
