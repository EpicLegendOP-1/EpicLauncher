package com.epicstudios.epiclauncher.legacy.mixin;

import java.util.Queue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.PriorityBlockingQueue;
import net.minecraft.client.render.BlockBufferBuilderStorage;
import net.minecraft.client.render.chunk.ChunkBuilder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ChunkBuilder.class)
public interface ChunkBuilderAccessor {
	@Accessor("field_13609") PriorityBlockingQueue<?> epic$queue();

	@Accessor("uploadQueue") Queue<?> epic$uploads();

	/** Empty desks: every thread that builds a chunk holds one. */
	@Accessor("threadBuffers") BlockingQueue<BlockBufferBuilderStorage> epic$buffers();

	/** How many desks there are. */
	@Accessor("field_13607") int epic$desks();
}
