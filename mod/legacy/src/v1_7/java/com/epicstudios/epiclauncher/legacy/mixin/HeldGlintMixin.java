package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.client.Modules;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.item.HeldItemRenderer;
import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Enchantment Glint: on the item in a hand. */
@Mixin(HeldItemRenderer.class)
public class HeldGlintMixin {
	@Redirect(method = "method_5731", at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL11;glColor4f(FFFF)V", ordinal = 0, remap = false))
	private void epic$color(float r, float g, float b, float a) {
		GL11.glColor4f(Modules.GLINT.red(r, b), Modules.GLINT.green(g, b), Modules.GLINT.blue(b), a);
	}

	@Redirect(method = "method_5731", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/MinecraftClient;getTime()J"))
	private long epic$speed() { return Modules.GLINT.time(MinecraftClient.getTime()); }
}
