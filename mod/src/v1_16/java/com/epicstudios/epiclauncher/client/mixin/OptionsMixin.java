package com.epicstudios.epiclauncher.client.mixin;

import com.epicstudios.epiclauncher.lite.mc.LiteMod;
import com.epicstudios.epiclauncher.platform.Game16;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Adds the client's keys to Minecraft's own list before the saved ones are read. */
@Mixin(Options.class)
public class OptionsMixin {
	@Mutable @Shadow @Final public KeyMapping[] keyMappings;

	@Inject(method = "load", at = @At("HEAD"))
	private void epic$keys(CallbackInfo ci) {
		LiteMod.start();
		keyMappings = Game16.withOwn(keyMappings);
	}
}
