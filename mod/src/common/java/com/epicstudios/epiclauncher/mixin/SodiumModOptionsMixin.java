package com.epicstudios.epiclauncher.mixin;

import com.epicstudios.epiclauncher.Theme;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Sodium's video settings colour each mod's pages with that mod's theme colour.
 * This gives every page Epic Launcher's purple. Skipped when Sodium isn't installed.
 */
@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.config.structure.ModOptions", remap = false)
public class SodiumModOptionsMixin {
	private static Object epic$theme;
	private static boolean epic$failed;

	@Inject(method = "theme", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
	private void epic$theme(CallbackInfoReturnable<Object> cir) {
		if (epic$failed) return;
		try {
			if (epic$theme == null) {
				epic$theme = Class.forName("net.caffeinemc.mods.sodium.client.gui.ColorTheme")
					.getConstructor(int.class).newInstance(Theme.PURPLE);
			}
			cir.setReturnValue(epic$theme);
		} catch (Throwable t) {
			epic$failed = true;
		}
	}
}
