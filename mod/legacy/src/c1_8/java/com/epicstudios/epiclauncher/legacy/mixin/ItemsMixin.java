package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.legacy.LegacyGame;
import net.minecraft.client.render.item.ItemRenderer;
import net.minecraft.client.render.model.BakedModel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemRenderer.class)
public class ItemsMixin {
	@Inject(method = "renderGlint", at = @At("HEAD"), cancellable = true)
	private void epic$glint(BakedModel model, CallbackInfo ci) {
		if (LegacyGame.glint == 0) ci.cancel();
	}
}
