package com.epicstudios.epiclauncher.lite.mc;

import com.epicstudios.epiclauncher.lite.Link;
import com.epicstudios.epiclauncher.lite.mc.mixin.SessionAccessor;
import com.mojang.authlib.minecraft.UserApiService;
import com.mojang.authlib.yggdrasil.YggdrasilAuthenticationService;
import java.io.InputStream;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.client.multiplayer.ProfileKeyPairManager;
import net.minecraft.client.multiplayer.chat.report.ReportEnvironment;
import net.minecraft.client.multiplayer.chat.report.ReportingContext;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** Small API differences, Minecraft 1.20.2 and newer (same session layout as the modern mod). */
public final class Compat {
	private Compat() {}

	public static Component text(String s) { return Component.literal(s); }

	public static ResourceLocation id(String ns, String path) { return ID.make(ns, path); }

	public static InputStream open(ResourceLocation id) throws Exception {
		return Minecraft.getInstance().getResourceManager().getResource(id).get().open();
	}

	public static String uuid() { return Minecraft.getInstance().getUser().getProfileId().toString(); }

	public static void apply(Link.Creds c) throws Exception {
		Minecraft mc = Minecraft.getInstance();
		String token = c.microsoft() ? c.accessToken : "0";
		UUID uuid = UUID.fromString(c.dashed());
		User u = Users.make(c.name, uuid, token, c.microsoft());
		SessionAccessor acc = (SessionAccessor) mc;
		acc.epic$setUser(u);
		UserApiService api = c.microsoft() ? new YggdrasilAuthenticationService(mc.getProxy()).createUserApiService(token) : UserApiService.OFFLINE;
		acc.epic$setUserApiService(api);
		acc.epic$setProfileFuture(c.microsoft()
			? CompletableFuture.supplyAsync(() -> Users.fetch(mc, uuid))
			: CompletableFuture.completedFuture(null));
		acc.epic$setUserPropertiesFuture(CompletableFuture.supplyAsync(() -> {
			try { return api.fetchProperties(); } catch (Exception e) { return UserApiService.OFFLINE_PROPERTIES; }
		}));
		acc.epic$setProfileKeyPairManager(c.microsoft() ? ProfileKeyPairManager.create(api, u, mc.gameDirectory.toPath()) : ProfileKeyPairManager.EMPTY_KEY_MANAGER);
		acc.epic$setReportingContext(ReportingContext.create(ReportEnvironment.local(), api));
	}
}
