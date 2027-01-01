package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.client.Modules;
import java.io.File;
import net.minecraft.client.util.ScreenshotUtils;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Minecraft picks the name for a screenshot that the player takes (F2), and writes the picture there a moment later. */
@Mixin(ScreenshotUtils.class)
public class ScreenshotMixin {
	@Inject(method = "getScreenshotFile", at = @At("RETURN"))
	private static void epic$taken(CallbackInfoReturnable<File> ci) {
		Modules.SCREENSHOTS.taken(ci.getReturnValue());
	}
}
