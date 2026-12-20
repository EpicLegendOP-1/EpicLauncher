package com.epicstudios.epiclauncher.lite.mc.mixin;

import com.mojang.authlib.minecraft.UserApiService;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.client.multiplayer.ProfileKeyPairManager;
import net.minecraft.client.multiplayer.chat.report.ReportingContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Minecraft.class)
public interface SessionAccessor {
	@Mutable @Accessor("user") void epic$setUser(User user);
	@Mutable @Accessor("userApiService") void epic$setUserApiService(UserApiService s);
	@Mutable @Accessor("profileFuture") void epic$setProfileFuture(CompletableFuture<?> f);
	@Mutable @Accessor("userPropertiesFuture") void epic$setUserPropertiesFuture(CompletableFuture<UserApiService.UserProperties> f);
	@Mutable @Accessor("profileKeyPairManager") void epic$setProfileKeyPairManager(ProfileKeyPairManager m);
	@Accessor("reportingContext") void epic$setReportingContext(ReportingContext c);
}
