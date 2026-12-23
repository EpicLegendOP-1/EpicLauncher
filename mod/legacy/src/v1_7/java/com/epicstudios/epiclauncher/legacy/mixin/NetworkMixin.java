package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.client.EpicClient;
import com.epicstudios.epiclauncher.client.Stats;
import com.epicstudios.epiclauncher.client.rewind.Rewind;
import com.epicstudios.epiclauncher.legacy.Fights;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.entity.Entity;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import net.minecraft.network.packet.s2c.play.GameJoinS2CPacket;
import net.minecraft.network.packet.s2c.play.WorldTimeUpdateS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Feeds the Combo and TPS mods. These all run on the game's own thread by the time they return. */
@Mixin(ClientPlayNetworkHandler.class)
public class NetworkMixin {
	@Inject(method = "onGameJoin", at = @At("RETURN"))
	private void epic$join(GameJoinS2CPacket p, CallbackInfo ci) {
		if (!Rewind.playing()) EpicClient.joined();
	}

	@Inject(method = "onEntityStatus", at = @At("RETURN"))
	private void epic$status(EntityStatusS2CPacket p, CallbackInfo ci) {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (p.getStatus() != 2 || mc.world == null || mc.field_3805 == null) return;
		Entity e = p.getEntity(mc.world);
		if (e != null) Fights.hurt(e.getEntityId());
	}

	@Inject(method = "onWorldTimeUpdate", at = @At("RETURN"))
	private void epic$time(WorldTimeUpdateS2CPacket p, CallbackInfo ci) {
		Stats.serverTime(p.getTime());
	}
}
