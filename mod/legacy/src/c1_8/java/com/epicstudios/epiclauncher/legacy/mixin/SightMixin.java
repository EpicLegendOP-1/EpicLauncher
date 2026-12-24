package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.legacy.Regions;
import com.epicstudios.epiclauncher.legacy.Sight;
import com.epicstudios.epiclauncher.legacy.Speed;
import java.util.List;
import java.util.Set;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.BaseFrustum;
import net.minecraft.client.render.BuiltChunkStorage;
import net.minecraft.client.render.CameraView;
import net.minecraft.client.render.DiffuseLighting;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.world.BuiltChunk;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.util.vector.Vector3f;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A faster search for visible chunks, and no search or sorting at all while nothing changes. */
@Mixin(WorldRenderer.class)
public abstract class SightMixin {
	@Shadow @Final private MinecraftClient client;
	@Shadow private ClientWorld world;
	@Shadow private BuiltChunkStorage chunks;
	@Shadow private int renderDistance, ticks;
	@Shadow private boolean needsTerrainUpdate;
	@Shadow private BaseFrustum capturedFrustum;
	@Shadow @SuppressWarnings("rawtypes") private List visibleChunks;

	@Shadow private Set<Direction> getOpenChunkFaces(BlockPos pos) { return null; }

	@Shadow protected abstract Vector3f getFacing(Entity entity, double tickDelta);

	@Shadow private void renderLayer(RenderLayer layer) {}

	@Unique private Sight epic$sight;
	@Unique private BlockPos epic$eye;
	@Unique private int epic$open, epic$openAt;

	@Inject(method = "setupTerrain", at = @At(value = "FIELD", opcode = Opcodes.PUTFIELD, target = "Lnet/minecraft/client/render/WorldRenderer;lastCameraYaw:D", shift = At.Shift.AFTER))
	private void epic$look(Entity e, double delta, CameraView view, int frame, boolean spectator, CallbackInfo ci) {
		if (!needsTerrainUpdate || capturedFrustum != null || !Speed.on()) return;
		epic$sight = Sight.of(epic$sight, (WorldRenderer) (Object) this, chunks.chunks, renderDistance, visibleChunks);
		if (epic$sight == null) return;
		needsTerrainUpdate = false;
		double x = e.prevTickX + (e.x - e.prevTickX) * delta, y = e.prevTickY + (e.y - e.prevTickY) * delta, z = e.prevTickZ + (e.z - e.prevTickZ) * delta;
		BlockPos eye = new BlockPos(x, y + e.getEyeHeight(), z);
		BlockPos home = new BlockPos(MathHelper.floor(x / 16) * 16, MathHelper.floor(y / 16) * 16, MathHelper.floor(z / 16) * 16);
		int open = 0;
		boolean walls = client.chunkCullingEnabled;
		if (eye.getY() >= 0 && eye.getY() < 256) {
			open = epic$openSides(eye);
			if (Integer.bitCount(open) == 1) {
				Vector3f f = getFacing(e, delta);
				open &= ~(1 << Direction.getFacing(f.x, f.y, f.z).getOpposite().ordinal());
			}
			if (spectator && world.getBlockState(eye).getBlock().hasTransparency()) walls = false;
		}
		visibleChunks = epic$sight.look(eye, home, view, open, walls, spectator);
	}

	/** Looks through all blocks of the section, so it is only done again when the player or the blocks may have changed. */
	@Unique
	private int epic$openSides(BlockPos eye) {
		int size = renderDistance * 2 + 1;
		BuiltChunk c = chunks.chunks[(Math.floorMod(eye.getZ() >> 4, size) * 16 + (eye.getY() >> 4)) * size + Math.floorMod(eye.getX() >> 4, size)];
		if (epic$openAt == ticks && eye.equals(epic$eye) && !c.method_10173()) return epic$open;
		int open = 0;
		for (Direction d : getOpenChunkFaces(eye)) open |= 1 << d.ordinal();
		epic$eye = eye;
		epic$openAt = ticks;
		return epic$open = open;
	}

	/** Blocks that change near the player are prepared on another thread too, like in newer versions, so the game doesn't stop for them. */
	@Redirect(method = "setupTerrain", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/WorldRenderer;isInChunk(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/client/world/BuiltChunk;)Z"))
	private boolean epic$near(WorldRenderer r, BlockPos home, BuiltChunk c) { return !Speed.on() && isInChunk(home, c); }

	@Shadow private boolean isInChunk(BlockPos pos, BuiltChunk chunk) { return false; }

	@Unique private final int[] epic$count = new int[4];

	@Inject(method = "renderLayer(Lnet/minecraft/client/render/RenderLayer;DILnet/minecraft/entity/Entity;)I", at = @At("HEAD"), cancellable = true)
	private void epic$again(RenderLayer layer, double delta, int eye, Entity e, CallbackInfoReturnable<Integer> cir) {
		Regions.choose(layer.ordinal(), visibleChunks, layer != RenderLayer.TRANSLUCENT && Speed.regions);
		if (!Regions.again) return;
		DiffuseLighting.disable();
		renderLayer(layer);
		cir.setReturnValue(epic$count[layer.ordinal()]);
	}

	@Inject(method = "renderLayer(Lnet/minecraft/client/render/RenderLayer;DILnet/minecraft/entity/Entity;)I", at = @At("RETURN"))
	private void epic$counted(RenderLayer layer, double delta, int eye, Entity e, CallbackInfoReturnable<Integer> cir) {
		epic$count[layer.ordinal()] = cir.getReturnValue();
	}
}
