package com.epicstudios.epiclauncher.client.mixin;

import com.epicstudios.epiclauncher.client.rewind.Recorder;
import io.netty.channel.Channel;
import io.netty.channel.ChannelHandlerContext;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Epic Rewind listens in front of the packet decoder of every connection to a server. */
@Mixin(Connection.class)
public class ConnectionMixin {
	@Shadow @Final private PacketFlow receiving;
	@Shadow private Channel channel;

	@Inject(method = "channelActive", at = @At("TAIL"), remap = false)
	private void epic$tap(ChannelHandlerContext ctx, CallbackInfo ci) {
		if (receiving == PacketFlow.CLIENTBOUND) Recorder.listen((Connection) (Object) this, ctx.pipeline());
	}

	/** The decompressor was just put right before the decoder; the recorder goes behind it again. */
	@Inject(method = "setupCompression", at = @At("TAIL"))
	private void epic$tapAgain(int threshold, CallbackInfo ci) {
		if (receiving == PacketFlow.CLIENTBOUND) Recorder.listen((Connection) (Object) this, channel.pipeline());
	}
}
