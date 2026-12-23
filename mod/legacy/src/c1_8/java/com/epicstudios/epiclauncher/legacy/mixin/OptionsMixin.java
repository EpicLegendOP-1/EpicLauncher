package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.legacy.LegacyKey;
import com.epicstudios.epiclauncher.legacy.LegacyMod;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.KeyBinding;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Adds the client's keys to Minecraft's own list before the saved ones are read. */
@Mixin(GameOptions.class)
public class OptionsMixin {
	@Shadow public KeyBinding[] allKeys;

	@Inject(method = "load", at = @At("HEAD"))
	private void epic$keys(CallbackInfo ci) {
		LegacyMod.start();
		allKeys = LegacyKey.withOwn(allKeys);
	}
}
