package com.epicstudios.epiclauncher;

import com.epicstudios.epiclauncher.mixin.MinecraftAccessor;
import com.epicstudios.epiclauncher.platform.Platform;
import com.mojang.authlib.minecraft.UserApiService;
import com.mojang.util.UndashedUuid;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.client.multiplayer.ProfileKeyPairManager;
import net.minecraft.client.multiplayer.chat.report.ReportEnvironment;
import net.minecraft.client.multiplayer.chat.report.ReportingContext;

/** Switches the running game to another account (only from menus, never inside a world). */
public final class Sessions {
	private Sessions() {}

	public static void apply(Minecraft mc, Bridge.Credentials c) {
		UUID uuid = c.uuid().contains("-") ? UUID.fromString(c.uuid()) : UndashedUuid.fromStringLenient(c.uuid());
		String token = c.microsoft() ? c.accessToken() : "0";
		User user = new User(c.name(), uuid, token, Optional.empty(), Optional.empty());
		UserApiService api = c.microsoft() ? Platform.createUserApiService(mc, token) : UserApiService.OFFLINE;

		MinecraftAccessor acc = (MinecraftAccessor) mc;
		acc.epic$setUser(user);
		acc.epic$setUserApiService(api);
		if (c.microsoft()) {
			acc.epic$setProfileFuture(CompletableFuture.supplyAsync(() -> mc.services().sessionService().fetchProfile(uuid, true)));
		} else {
			acc.epic$setProfileFuture(CompletableFuture.completedFuture(null));
		}
		acc.epic$setUserPropertiesFuture(CompletableFuture.supplyAsync(() -> {
			try {
				return api.fetchProperties();
			} catch (Exception e) {
				return UserApiService.OFFLINE_PROPERTIES;
			}
		}));
		acc.epic$setProfileKeyPairManager(c.microsoft()
			? ProfileKeyPairManager.create(api, user, mc.gameDirectory.toPath())
			: ProfileKeyPairManager.EMPTY_KEY_MANAGER);
		acc.epic$setReportingContext(ReportingContext.create(ReportEnvironment.local(), api));
		EpicLauncherMod.LOG.info("Epic Launcher: now playing as {}", c.name());
	}
}
