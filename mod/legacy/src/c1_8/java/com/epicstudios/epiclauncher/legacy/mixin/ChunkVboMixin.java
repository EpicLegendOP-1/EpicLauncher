package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.legacy.Regions;
import net.minecraft.client.render.VertexBuffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(VertexBuffer.class)
public class ChunkVboMixin implements Regions.Section {
	@Unique private Regions.Slice epic$slice;
	@Unique private Object epic$chunk;
	@Unique private int epic$layer;

	@Override public Regions.Slice epic$slice() { return epic$slice; }

	@Override public void epic$slice(Regions.Slice s) { epic$slice = s; }

	@Override public void epic$home(Object chunk, int layer) {
		epic$chunk = chunk;
		epic$layer = layer;
	}

	@Override public Object epic$chunk() { return epic$chunk; }

	@Override public int epic$layer() { return epic$layer; }

	@Inject(method = "delete", at = @At("HEAD"))
	private void epic$free(CallbackInfo ci) { Regions.free(this); }
}
