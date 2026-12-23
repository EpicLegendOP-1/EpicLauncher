package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.legacy.LegacyRecorder;
import io.netty.channel.ChannelHandlerContext;
import net.minecraft.network.ClientConnection;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Epic Rewind listens in front of the packet decoder of every connection to a server. */
@Mixin(ClientConnection.class)
public class ConnectionMixin {
	@Shadow @Final private boolean isClient;

	@Inject(method = "channelActive", at = @At("TAIL"), remap = false)
	private void epic$tap(ChannelHandlerContext ctx, CallbackInfo ci) {
		if (isClient) LegacyRecorder.listen((ClientConnection) (Object) this, ctx.pipeline());
	}
}
