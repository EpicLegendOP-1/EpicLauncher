package com.epicstudios.epiclauncher.client.mixin;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Which parts of their skin a player shows; carries the emotes. */
@Mixin(Player.class)
public interface PartsAccessor {
	@Accessor("DATA_PLAYER_MODE_CUSTOMISATION")
	static EntityDataAccessor<Byte> epic$parts() { throw new AssertionError(); }
}
