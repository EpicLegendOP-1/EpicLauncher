package com.epicstudios.epiclauncher.client.mixin;

import com.epicstudios.epiclauncher.platform.Game16;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ItemStack.class)
public class GlintMixin {
	@ModifyReturnValue(method = "hasFoil", at = @At("RETURN"))
	private boolean epic$glint(boolean on) {
		return on && Game16.glint > 0;
	}
}
