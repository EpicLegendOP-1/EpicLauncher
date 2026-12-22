package com.epicstudios.epiclauncher.client.mixin;

import com.epicstudios.epiclauncher.client.rewind.Recorder;
import io.netty.channel.ChannelPipeline;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Epic Rewind listens in front of the packet decoder of every connection to a server. */
@Mixin(Connection.class)
public abstract class ConnectionMixin {
	@Shadow public abstract PacketFlow getReceiving();

	@Inject(method = "configurePacketHandler", at = @At("TAIL"))
	private void epic$tap(ChannelPipeline pipeline, CallbackInfo ci) {
		if (getReceiving() == PacketFlow.CLIENTBOUND && pipeline.get("inbound_config") != null) {
			pipeline.addBefore("inbound_config", "epic_rewind", new Recorder.Tap((Connection) (Object) this));
		}
	}
}
