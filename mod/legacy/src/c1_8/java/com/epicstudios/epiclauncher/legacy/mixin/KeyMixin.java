package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.client.Stats;
import com.epicstudios.epiclauncher.legacy.LegacyKey;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.KeyBinding;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Tells the client's keys about every press, and counts clicks for the CPS mods. */
@Mixin(KeyBinding.class)
public class KeyMixin {
	@Inject(method = "onKeyPressed", at = @At("HEAD"))
	private static void epic$press(int code, CallbackInfo ci) {
		LegacyKey.pressed(code);
		GameOptions o = MinecraftClient.getInstance().options;
		if (o == null || code == 0) return;
		if (o.attackKey.getCode() == code) Stats.click(false);
		else if (o.useKey.getCode() == code) Stats.click(true);
	}

	@Inject(method = "setKeyPressed", at = @At("HEAD"))
	private static void epic$state(int code, boolean down, CallbackInfo ci) {
		LegacyKey.state(code, down);
	}

	@Inject(method = "releaseAllKeys", at = @At("HEAD"))
	private static void epic$release(CallbackInfo ci) {
		LegacyKey.releaseAll();
	}
}
