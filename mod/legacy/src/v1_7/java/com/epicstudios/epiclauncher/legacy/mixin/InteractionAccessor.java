package com.epicstudios.epiclauncher.legacy.mixin;

import net.minecraft.client.network.ClientPlayerInteractionManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ClientPlayerInteractionManager.class)
public interface InteractionAccessor {
	@Accessor("currentBreakingProgress") float epic$progress();

	@Accessor("breakingBlock") boolean epic$breaking();
}
