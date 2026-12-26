package com.epicstudios.epiclauncher.legacy.mixin;

import net.minecraft.server.LanServerPinger;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(LanServerPinger.class)
public interface LanPortAccessor {
	@Accessor("addressPort") String epic$port();
}
