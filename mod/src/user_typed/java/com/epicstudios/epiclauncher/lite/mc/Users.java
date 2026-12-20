package com.epicstudios.epiclauncher.lite.mc;

import java.util.Optional;
import java.util.UUID;
import net.minecraft.client.User;

final class Users {
	private Users() {}
	static User make(String name, UUID uuid, String token, boolean msa) {
		return new User(name, uuid, token, Optional.empty(), Optional.empty(), msa ? User.Type.MSA : User.Type.LEGACY);
	}
	static Object fetch(net.minecraft.client.Minecraft mc, UUID uuid) { return mc.getMinecraftSessionService().fetchProfile(uuid, true); }
}
