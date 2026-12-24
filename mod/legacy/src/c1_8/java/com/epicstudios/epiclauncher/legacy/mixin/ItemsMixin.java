package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.legacy.LegacyGame;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.item.ItemRenderer;
import net.minecraft.client.render.model.BakedModel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemRenderer.class)
public class ItemsMixin {
	@Inject(method = "renderGlint", at = @At("HEAD"), cancellable = true)
	private void epic$glint(BakedModel model, CallbackInfo ci) {
		if (LegacyGame.glint == 0) ci.cancel();
	}

	@ModifyConstant(method = "renderGlint", constant = @Constant(intValue = -8372020))
	private int epic$glintColor(int color) { return Modules.GLINT.argb(color); }

	@Redirect(method = "renderGlint", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/MinecraftClient;getTime()J"))
	private long epic$glintSpeed() { return Modules.GLINT.time(MinecraftClient.getTime()); }
}
