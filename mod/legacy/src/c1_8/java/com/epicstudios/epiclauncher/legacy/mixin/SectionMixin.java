package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.legacy.Regions;
import com.epicstudios.epiclauncher.legacy.Speed;
import net.minecraft.client.render.VertexBuffer;
import net.minecraft.client.world.BuiltChunk;
import net.minecraft.client.world.ChunkAssemblyHelper;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Tells the buffers of a chunk section where they belong, and empties them when it moves. */
@Mixin(BuiltChunk.class)
public class SectionMixin implements Speed.Holder {
	@Shadow @Final private VertexBuffer[] field_11081;
	@Shadow public ChunkAssemblyHelper field_11070;
	@Unique private World epic$askedIn;
	@Unique private int epic$asked, epic$holds;

	@Override
	public int epic$holds(World world, int tick) {
		if (epic$asked == tick && epic$askedIn == world) return epic$holds;
		epic$asked = tick;
		epic$askedIn = world;
		BlockPos pos = ((BuiltChunk) (Object) this).getPos();
		return epic$holds = (world.getChunk(pos).getEntities()[pos.getY() >> 4].isEmpty() ? 0 : 1) | (field_11070.getBlockEntities().isEmpty() ? 0 : 2);
	}

	@Inject(method = "<init>", at = @At("TAIL"))
	private void epic$home(CallbackInfo ci) {
		for (int i = 0; i < field_11081.length; i++) if (field_11081[i] != null) ((Regions.Section) field_11081[i]).epic$home(this, i);
	}

	@Inject(method = "method_10159", at = @At("TAIL"))
	private void epic$other(CallbackInfo ci) { Regions.changed(); }

	@Inject(method = "method_10171", at = @At("HEAD"))
	private void epic$clear(CallbackInfo ci) {
		Regions.changed();
		epic$askedIn = null;
		if (field_11081 == null) return; // still being made
		for (VertexBuffer b : field_11081) if (b != null) Regions.free((Regions.Owner) b);
	}
}
