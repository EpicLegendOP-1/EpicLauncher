package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.legacy.Regions;
import net.minecraft.client.render.VertexBuffer;
import net.minecraft.client.world.BuiltChunk;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Tells the buffers of a chunk section where they belong, and empties them when it moves. */
@Mixin(BuiltChunk.class)
public class SectionMixin {
	@Shadow @Final private VertexBuffer[] field_11081;

	@Inject(method = "<init>", at = @At("TAIL"))
	private void epic$home(CallbackInfo ci) {
		for (int i = 0; i < field_11081.length; i++) if (field_11081[i] != null) ((Regions.Section) field_11081[i]).epic$home(this, i);
	}

	@Inject(method = "method_10171", at = @At("HEAD"))
	private void epic$clear(CallbackInfo ci) {
		if (field_11081 == null) return; // still being made
		for (VertexBuffer b : field_11081) if (b != null) Regions.free((Regions.Owner) b);
	}
}
