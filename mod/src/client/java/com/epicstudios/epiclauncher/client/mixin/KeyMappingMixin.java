package com.epicstudios.epiclauncher.client.mixin;

import com.epicstudios.epiclauncher.client.Stats;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Counts attack and use clicks for the CPS mods. */
@Mixin(KeyMapping.class)
public class KeyMappingMixin {
	@Inject(method = "click", at = @At("HEAD"))
	private static void epic$click(InputConstants.Key key, CallbackInfo ci) {
		Options o = Minecraft.getInstance().options;
		if (o == null) return;
		String name = key.getName();
		if (o.keyAttack.saveString().equals(name)) Stats.click(false);
		else if (o.keyUse.saveString().equals(name)) Stats.click(true);
	}
}
