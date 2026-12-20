package com.epicstudios.epiclauncher.platform;

import com.mojang.authlib.minecraft.UserApiService;
import com.mojang.authlib.services.MinecraftServicesDiscoveryService;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;

/** Creates the Mojang user API service (26.4). */
public final class Auth {
	private Auth() {}

	public static UserApiService create(Minecraft mc, String token) {
		return MinecraftServicesDiscoveryService.create(mc.getProxy(), true, SharedConstants.getCurrentVersion().id())
			.createUserApiService(token);
	}
}
