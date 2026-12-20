package com.epicstudios.epiclauncher.lite.mc.mixin;

import com.mojang.authlib.minecraft.UserApiService;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Minecraft.class)
public interface SessionAccessor {
	@Mutable @Accessor("user") void epic$setUser(User user);
	@Mutable @Accessor("userApiService") void epic$setUserApiService(UserApiService s);
}
