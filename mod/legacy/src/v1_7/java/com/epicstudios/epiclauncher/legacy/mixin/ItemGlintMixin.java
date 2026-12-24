package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.client.Modules;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.item.ItemRenderer;
import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Enchantment Glint: on dropped items and in slots. */
@Mixin(ItemRenderer.class)
public class ItemGlintMixin {
	@Redirect(method = "method_4335", at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL11;glColor4f(FFFF)V", ordinal = 1, remap = false))
	private void epic$color(float r, float g, float b, float a) {
		GL11.glColor4f(Modules.GLINT.red(r, b), Modules.GLINT.green(g, b), Modules.GLINT.blue(b), a);
	}

	@Redirect(method = "method_6920", at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL11;glColor4f(FFFF)V", ordinal = 0, remap = false))
	private void epic$slotColor(float r, float g, float b, float a) {
		GL11.glColor4f(Modules.GLINT.red(r, b), Modules.GLINT.green(g, b), Modules.GLINT.blue(b), a);
	}

	@Redirect(method = "method_4335", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/MinecraftClient;getTime()J"))
	private long epic$speed() { return Modules.GLINT.time(MinecraftClient.getTime()); }

	@Redirect(method = "method_1543", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/MinecraftClient;getTime()J"))
	private long epic$speedInSlots() { return Modules.GLINT.time(MinecraftClient.getTime()); }
}
