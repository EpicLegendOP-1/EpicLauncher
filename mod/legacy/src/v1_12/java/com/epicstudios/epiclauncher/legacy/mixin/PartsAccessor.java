package com.epicstudios.epiclauncher.legacy.mixin;

import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Which parts of their skin a player shows; carries the emotes. */
@Mixin(PlayerEntity.class)
public interface PartsAccessor {
	@Accessor("field_14796")
	static TrackedData<Byte> epic$parts() { throw new AssertionError(); }
}
