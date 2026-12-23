package com.epicstudios.epiclauncher.client.mixin;

import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(MultiPlayerGameMode.class)
public interface BreakAccessor {
	@Accessor("destroyProgress") float epic$progress();
}
