package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.legacy.LegacyRecorder;
import io.netty.channel.Channel;
import io.netty.channel.ChannelHandlerContext;
import net.minecraft.network.ClientConnection;
import net.minecraft.network.NetworkSide;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Epic Rewind listens in front of the packet decoder of every connection to a server. */
@Mixin(ClientConnection.class)
public class ConnectionMixin {
	@Shadow private NetworkSide side;
	@Shadow private Channel channel;

	@Inject(method = "channelActive", at = @At("TAIL"), remap = false)
	private void epic$tap(ChannelHandlerContext ctx, CallbackInfo ci) {
		if (side == NetworkSide.CLIENTBOUND) LegacyRecorder.listen((ClientConnection) (Object) this, ctx.pipeline());
	}

	/** The decompressor was just put right before the decoder; the recorder goes behind it again. */
	@Inject(method = "setCompressionThreshold", at = @At("TAIL"))
	private void epic$tapAgain(int threshold, CallbackInfo ci) {
		if (side == NetworkSide.CLIENTBOUND) LegacyRecorder.listen((ClientConnection) (Object) this, channel.pipeline());
	}

	/**
	 * The game turns reading off before a packet of a new state and on again after it. When it sends its first packets
	 * just as the connection gets ready, network code of these versions can put "off" last, and joining hangs until it
	 * times out. Asking for the next data once more does no harm when everything went right.
	 */
	@Inject(method = "setState", at = @At("TAIL"))
	private void epic$keepReading(CallbackInfo ci) {
		if (side == NetworkSide.CLIENTBOUND) channel.read();
	}
}
