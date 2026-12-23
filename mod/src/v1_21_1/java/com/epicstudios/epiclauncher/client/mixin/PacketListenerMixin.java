package com.epicstudios.epiclauncher.client.mixin;

import com.epicstudios.epiclauncher.client.Stats;
import com.epicstudios.epiclauncher.platform.Api;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundDamageEventPacket;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Feeds the Combo and TPS mods. */
@Mixin(ClientPacketListener.class)
public class PacketListenerMixin {
	@Inject(method = "handleDamageEvent", at = @At("RETURN"))
	private void epic$damage(ClientboundDamageEventPacket p, CallbackInfo ci) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null) Stats.damage(p.entityId(), p.sourceCauseId(), mc.player.getId());
	}

	@Inject(method = "handleSetTime", at = @At("RETURN"))
	private void epic$time(ClientboundSetTimePacket p, CallbackInfo ci) {
		Stats.serverTime(Api.gameTime(p));
	}
}
