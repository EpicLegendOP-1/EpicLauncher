package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.client.rewind.Session;
import com.epicstudios.epiclauncher.legacy.Old;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Breaking a block makes its particles here only; the server doesn't send them back. */
@Mixin(ClientPlayerInteractionManager.class)
public class BreakMixin {
	@Redirect(method = "method_1223", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;dispatchEvent(IIIII)V"))
	private void epic$record(World world, int type, int x, int y, int z, int data) {
		world.dispatchEvent(type, x, y, z, data);
		Session s = Session.active();
		if (s != null) s.event(type, Old.pos(x, y, z), data);
	}
}
