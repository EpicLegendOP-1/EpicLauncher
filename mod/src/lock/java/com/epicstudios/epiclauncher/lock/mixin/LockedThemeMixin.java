package com.epicstudios.epiclauncher.lock.mixin;

import net.fabricmc.loader.api.metadata.ModMetadata;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Keeps the theme's textures out of a locked game: Fabric API skips a mod whose resource pack is null. */
@Pseudo
@Mixin(targets = {
	"net.fabricmc.fabric.impl.resource.loader.ModNioResourcePack", // Minecraft 1.20 - 1.21.10
	"net.fabricmc.fabric.impl.resource.pack.ModNioPackResources"
}, remap = false)
public class LockedThemeMixin {
	@Inject(method = "create", at = @At("RETURN"), cancellable = true, require = 0, remap = false)
	private static void epic$skip(CallbackInfoReturnable<Object> cir) {
		Object pack = cir.getReturnValue();
		if (pack == null) return;
		try {
			ModMetadata mod = (ModMetadata) pack.getClass().getMethod("getFabricModMetadata").invoke(pack);
			if (mod.getId().equals("epiclauncher")) cir.setReturnValue(null);
		} catch (ReflectiveOperationException e) {
			// another Fabric API: the theme stays, everything else is still off
		}
	}
}
