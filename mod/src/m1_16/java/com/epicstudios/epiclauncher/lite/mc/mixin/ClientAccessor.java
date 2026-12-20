package com.epicstudios.epiclauncher.lite.mc.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Minecraft.class)
public interface ClientAccessor {
	@Mutable
	@Accessor("user")
	void epic$setUser(User user);
}
