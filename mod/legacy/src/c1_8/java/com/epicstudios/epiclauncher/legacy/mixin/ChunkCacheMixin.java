package com.epicstudios.epiclauncher.legacy.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.util.collection.LongObjectStorage;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.ClientChunkProvider;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Every look at a block asks for its chunk; the ones around the player are kept in a small table. */
@Mixin(ClientChunkProvider.class)
public class ChunkCacheMixin {
	/** Read by the threads that build chunks too, but only the game's own thread writes to it. */
	@Unique private final Chunk[] epic$near = new Chunk[4096];

	@Unique
	private static int epic$place(int x, int z) { return x & 63 | (z & 63) << 6; }

	@Redirect(method = "getChunk(II)Lnet/minecraft/world/chunk/Chunk;", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/collection/LongObjectStorage;get(J)Ljava/lang/Object;"))
	private Object epic$get(LongObjectStorage<?> all, long key) {
		int x = (int) key, z = (int) (key >>> 32), i = epic$place(x, z);
		Chunk c = epic$near[i];
		if (c != null && c.chunkX == x && c.chunkZ == z) return c;
		Object found = all.get(key);
		if (found != null && MinecraftClient.getInstance().isOnThread()) epic$near[i] = (Chunk) found;
		return found;
	}

	@Inject(method = "unloadChunk", at = @At("RETURN"))
	private void epic$gone(int x, int z, CallbackInfo ci) { epic$near[epic$place(x, z)] = null; }

	@Inject(method = "getOrGenerateChunk", at = @At("RETURN"))
	private void epic$come(int x, int z, CallbackInfoReturnable<Chunk> cir) { epic$near[epic$place(x, z)] = null; }
}
