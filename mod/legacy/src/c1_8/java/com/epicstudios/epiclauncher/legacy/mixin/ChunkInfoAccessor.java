package com.epicstudios.epiclauncher.legacy.mixin;

import net.minecraft.client.world.BuiltChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(targets = "net.minecraft.client.render.WorldRenderer$ChunkInfo")
public interface ChunkInfoAccessor {
	@Accessor("chunk") BuiltChunk epic$chunk();
}
