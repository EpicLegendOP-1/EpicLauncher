package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.legacy.LegacyGame;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The glint is drawn in several places here, and all of them ask the item first. */
@Mixin(ItemStack.class)
public class ItemsMixin {
	@Inject(method = "hasEnchantmentGlint", at = @At("HEAD"), cancellable = true)
	private void epic$glint(CallbackInfoReturnable<Boolean> cir) {
		if (LegacyGame.glint == 0) cir.setReturnValue(false);
	}
}
