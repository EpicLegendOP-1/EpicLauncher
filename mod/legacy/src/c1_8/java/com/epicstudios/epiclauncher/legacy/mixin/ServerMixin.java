package com.epicstudios.epiclauncher.legacy.mixin;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.integrated.IntegratedServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Fixes a freeze of Minecraft itself: leaving a world waits for a last task of its server, which
 * never runs when the server was quicker and has already stopped.
 */
@Mixin(IntegratedServer.class)
public class ServerMixin {
	@Redirect(method = "stopRunning", at = @At(value = "INVOKE", target = "Lcom/google/common/util/concurrent/Futures;getUnchecked(Ljava/util/concurrent/Future;)Ljava/lang/Object;", remap = false))
	private Object epic$wait(Future<?> task) {
		while (true) {
			try {
				return task.get(50, TimeUnit.MILLISECONDS);
			} catch (TimeoutException e) {
				if (!((MinecraftServer) (Object) this).isRunning()) return null;
			} catch (InterruptedException e) {
				return null;
			} catch (ExecutionException e) {
				throw new RuntimeException(e.getCause());
			}
		}
	}
}
