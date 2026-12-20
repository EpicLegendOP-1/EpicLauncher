package com.epicstudios.epiclauncher.mixin;

import com.mojang.authlib.minecraft.UserApiService;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.client.multiplayer.ProfileKeyPairManager;
import net.minecraft.client.multiplayer.chat.report.ReportingContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Lets the account switcher replace the signed-in user while the game runs. */
@Mixin(Minecraft.class)
public interface MinecraftAccessor {
	@Mutable
	@Accessor("user")
	void epic$setUser(User user);

	@Mutable
	@Accessor("profileFuture")
	void epic$setProfileFuture(CompletableFuture<?> future); // ProfileResult moved package in 26.x

	@Mutable
	@Accessor("userApiService")
	void epic$setUserApiService(UserApiService service);

	@Mutable
	@Accessor("userPropertiesFuture")
	void epic$setUserPropertiesFuture(CompletableFuture<UserApiService.UserProperties> future);

	@Mutable
	@Accessor("profileKeyPairManager")
	void epic$setProfileKeyPairManager(ProfileKeyPairManager manager);

	@Accessor("reportingContext")
	void epic$setReportingContext(ReportingContext context);
}
