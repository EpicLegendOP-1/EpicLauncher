package com.epicstudios.epiclauncher.platform;

import com.mojang.authlib.minecraft.UserApiService;
import com.mojang.authlib.yggdrasil.YggdrasilAuthenticationService;
import net.minecraft.client.Minecraft;

/** Creates the Mojang user API service (1.21.x and 26.2). */
public final class Auth {
	private Auth() {}

	public static UserApiService create(Minecraft mc, String token) {
		return new YggdrasilAuthenticationService(mc.getProxy()).createUserApiService(token);
	}
}
