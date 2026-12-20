package com.epicstudios.epiclauncher.lite.mc;

import com.epicstudios.epiclauncher.lite.Link;
import com.epicstudios.epiclauncher.lite.mc.mixin.SessionAccessor;
import java.io.InputStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.resources.ResourceLocation;

/** Small API differences, Minecraft 1.16 - 1.17. */
public final class Compat {
	private Compat() {}

	public static Component text(String s) { return new TextComponent(s); }

	public static InputStream open(ResourceLocation id) throws Exception {
		return Minecraft.getInstance().getResourceManager().getResource(id).getInputStream();
	}

	public static void apply(Link.Creds c) {
		User u = new User(c.name, c.uuid.replace("-", ""), c.microsoft() ? c.accessToken : "0", c.microsoft() ? "mojang" : "legacy");
		((SessionAccessor) Minecraft.getInstance()).epic$setUser(u);
	}
}
