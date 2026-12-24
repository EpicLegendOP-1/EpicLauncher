package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.client.rewind.Session;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Breaking a block makes its particles here only; the server doesn't send them back. */
@Mixin(ClientPlayerInteractionManager.class)
public class BreakMixin {
	@Redirect(method = "method_12233", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;syncGlobalEvent(ILnet/minecraft/util/math/BlockPos;I)V"))
	private void epic$record(World world, int type, BlockPos pos, int data) {
		Session s = Session.active();
		if (s != null) s.event(type, pos.asLong(), data);
		world.syncGlobalEvent(type, pos, data);
	}
}
