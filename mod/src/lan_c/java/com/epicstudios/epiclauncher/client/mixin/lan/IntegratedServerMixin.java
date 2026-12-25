package com.epicstudios.epiclauncher.client.mixin.lan;

import net.minecraft.client.server.IntegratedServer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.players.NameAndId;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** In a world with commands, this version looks only at "guests may use commands" and forgets who is an operator. */
@Mixin(IntegratedServer.class)
abstract class IntegratedServerMixin {
	@Inject(method = "getProfilePermissions(Lnet/minecraft/server/players/NameAndId;)Lnet/minecraft/server/permissions/LevelBasedPermissionSet;", at = @At("HEAD"), cancellable = true)
	private void epic$operators(NameAndId who, CallbackInfoReturnable<LevelBasedPermissionSet> cir) {
		MinecraftServer s = (MinecraftServer) (Object) this;
		if (s.getPlayerList() != null && !s.isSingleplayerOwner(who) && s.getPlayerList().getOps().get(who) != null) cir.setReturnValue(s.operatorUserPermissions());
	}
}
