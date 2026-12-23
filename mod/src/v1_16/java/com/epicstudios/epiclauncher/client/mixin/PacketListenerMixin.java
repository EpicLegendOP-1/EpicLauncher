package com.epicstudios.epiclauncher.client.mixin;

import com.epicstudios.epiclauncher.client.EpicClient;
import com.epicstudios.epiclauncher.client.Stats;
import com.epicstudios.epiclauncher.client.rewind.Rewind;
import com.epicstudios.epiclauncher.platform.Fights;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.network.protocol.game.ClientboundLoginPacket;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Feeds the Combo and TPS mods. These all run on the game's own thread by the time they return. */
@Mixin(ClientPacketListener.class)
public class PacketListenerMixin {
	@Inject(method = "handleLogin", at = @At("RETURN"))
	private void epic$join(ClientboundLoginPacket p, CallbackInfo ci) {
		if (!Rewind.playing()) EpicClient.joined();
	}

	@Inject(method = "handleEntityEvent", at = @At("RETURN"))
	private void epic$status(ClientboundEntityEventPacket p, CallbackInfo ci) {
		Minecraft mc = Minecraft.getInstance();
		int id = p.getEventId();
		// hurt, by thorns, by drowning, by fire, by a sweet berry bush
		if (id != 2 && id != 33 && id != 36 && id != 37 && id != 44 || mc.level == null || mc.player == null) return;
		Entity e = p.getEntity(mc.level);
		if (e != null) Fights.hurt(e.getId());
	}

	@Inject(method = "handleSetTime", at = @At("RETURN"))
	private void epic$time(ClientboundSetTimePacket p, CallbackInfo ci) {
		Stats.serverTime(p.getGameTime());
	}
}
