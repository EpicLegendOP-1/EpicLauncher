package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.legacy.Regions;
import net.minecraft.client.render.world.AbstractChunkRenderManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractChunkRenderManager.class)
public class ChunkViewMixin {
	@Inject(method = "setViewPos", at = @At("HEAD"))
	private void epic$view(double x, double y, double z, CallbackInfo ci) { Regions.view(x, y, z); }
}
