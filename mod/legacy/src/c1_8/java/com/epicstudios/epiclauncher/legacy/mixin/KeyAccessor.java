package com.epicstudios.epiclauncher.legacy.mixin;

import net.minecraft.client.option.KeyBinding;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(KeyBinding.class)
public interface KeyAccessor {
	@Accessor("pressed") void epic$setPressed(boolean down);
}
