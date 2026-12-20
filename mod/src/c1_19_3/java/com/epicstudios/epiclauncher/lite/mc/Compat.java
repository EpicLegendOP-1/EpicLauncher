package com.epicstudios.epiclauncher.lite.mc;

import com.epicstudios.epiclauncher.lite.Link;
import com.epicstudios.epiclauncher.lite.mc.mixin.SessionAccessor;
import com.mojang.authlib.minecraft.UserApiService;
import com.mojang.authlib.yggdrasil.YggdrasilAuthenticationService;
import java.io.InputStream;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.client.multiplayer.ProfileKeyPairManager;
import net.minecraft.client.multiplayer.chat.report.ReportEnvironment;
import net.minecraft.client.multiplayer.chat.report.ReportingContext;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** Small API differences, Minecraft 1.19.3 - 1.20.1. */
public final class Compat {
	private Compat() {}

	public static Component text(String s) { return Component.literal(s); }

	public static InputStream open(ResourceLocation id) throws Exception {
		return Minecraft.getInstance().getResourceManager().getResource(id).get().open();
	}

	public static void apply(Link.Creds c) throws Exception {
		Minecraft mc = Minecraft.getInstance();
		String token = c.microsoft() ? c.accessToken : "0";
		User u = new User(c.name, c.uuid.replace("-", ""), token, Optional.empty(), Optional.empty(), c.microsoft() ? User.Type.MSA : User.Type.LEGACY);
		SessionAccessor acc = (SessionAccessor) mc;
		acc.epic$setUser(u);
		UserApiService api = c.microsoft() ? new YggdrasilAuthenticationService(mc.getProxy()).createUserApiService(token) : UserApiService.OFFLINE;
		acc.epic$setUserApiService(api);
		acc.epic$setProfileKeyPairManager(c.microsoft() ? ProfileKeyPairManager.create(api, u, mc.gameDirectory.toPath()) : ProfileKeyPairManager.EMPTY_KEY_MANAGER);
		acc.epic$setReportingContext(ReportingContext.create(ReportEnvironment.local(), api));
	}
}
