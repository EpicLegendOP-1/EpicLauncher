package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.legacy.Regions;
import com.epicstudios.epiclauncher.legacy.Speed;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.VertexBuffer;
import net.minecraft.client.render.chunk.ChunkBuilder;
import net.minecraft.client.world.BuiltChunk;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChunkBuilder.class)
public class ChunkUploadMixin {
	@Inject(method = "uploadVertexBuffer", at = @At("HEAD"), cancellable = true)
	private void epic$together(BufferBuilder faces, VertexBuffer to, CallbackInfo ci) {
		Regions.Section s = (Regions.Section) to;
		if (!Speed.regions || s.epic$chunk() == null) return;
		BlockPos p = ((BuiltChunk) s.epic$chunk()).getPos();
		Regions.upload(s, s.epic$layer(), p.getX(), p.getY(), p.getZ(), faces.getByteBuffer(), faces.getVertexCount());
		faces.reset();
		ci.cancel();
	}
}
