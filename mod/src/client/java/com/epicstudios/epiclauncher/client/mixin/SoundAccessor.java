package com.epicstudios.epiclauncher.client.mixin;

import net.minecraft.client.resources.sounds.AbstractSoundInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The loudness and pitch a sound was asked to have, which can be read before its file is chosen. */
@Mixin(AbstractSoundInstance.class)
public interface SoundAccessor {
	@Accessor("volume")
	float epic$volume();

	@Accessor("pitch")
	float epic$pitch();
}
