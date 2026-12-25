package com.epicstudios.epiclauncher.legacy.mixin;

import net.minecraft.server.LanServerPinger;
import net.minecraft.server.integrated.IntegratedServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(IntegratedServer.class)
public interface LanAccessor {
	/** Tells the local network about the open world, and knows its port. */
	@Accessor("pinger") LanServerPinger epic$pinger();
}
