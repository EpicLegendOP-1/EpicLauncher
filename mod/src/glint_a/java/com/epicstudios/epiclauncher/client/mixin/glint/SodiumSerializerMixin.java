package com.epicstudios.epiclauncher.client.mixin.glint;

import com.epicstudios.epiclauncher.platform.LastSerializer;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.VertexFormat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Sodium takes a lock and searches a map for every face of every item, nearly always for the same answer.
 * Remembering the last one saves that. Left out by itself when Sodium is missing or has changed.
 */
@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.vertex.serializers.VertexSerializerRegistryImpl", remap = false)
public class SodiumSerializerMixin {
	/** Read and replaced as a whole, so other threads never see half of it. */
	@Unique private LastSerializer epic$last;

	@Inject(method = "get", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
	private void epic$again(CallbackInfoReturnable<Object> cir, @Local(argsOnly = true, ordinal = 0) VertexFormat from, @Local(argsOnly = true, ordinal = 1) VertexFormat to) {
		LastSerializer last = epic$last;
		if (last != null && last.from() == from && last.to() == to) cir.setReturnValue(last.serializer());
	}

	@Inject(method = "get", at = @At("RETURN"), require = 0, remap = false)
	private void epic$remember(CallbackInfoReturnable<Object> cir, @Local(argsOnly = true, ordinal = 0) VertexFormat from, @Local(argsOnly = true, ordinal = 1) VertexFormat to) {
		epic$last = new LastSerializer(from, to, cir.getReturnValue());
	}
}
