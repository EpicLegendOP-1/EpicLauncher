package com.epicstudios.epiclauncher.legacy.mixin;

import java.util.Set;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.render.chunk.ChunkBuilder;
import net.minecraft.client.world.BuiltChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(WorldRenderer.class)
public interface WorldRendererAccessor {
	@Accessor("chunksToRebuild") Set<BuiltChunk> epic$rebuild();

	@Accessor("chunkBuilder") ChunkBuilder epic$builder();
}
