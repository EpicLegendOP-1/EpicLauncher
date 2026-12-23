package com.epicstudios.epiclauncher.legacy;

import com.epicstudios.epiclauncher.client.Game;
import com.epicstudios.epiclauncher.legacy.mixin.LookAccessor;
import com.mojang.blaze3d.platform.GLX;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Set;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.ShaderEffect;
import net.minecraft.client.resource.ResourceMetadataProvider;
import net.minecraft.resource.Resource;
import net.minecraft.resource.ResourceManager;
import net.minecraft.util.Identifier;

/** Shows the world through one of our post effects, the way Minecraft does it while you look through a creeper. */
final class Looks {
	private Looks() {}

	private static final MinecraftClient mc = MinecraftClient.getInstance();
	private static String now = "";
	private static ShaderEffect effect;
	/** The picture the effect was made for; an export draws into another one. */
	private static Framebuffer on;

	static void set(String name) {
		if (name.isEmpty() && now.isEmpty() || !GLX.supportsFbo() || !GLX.areShadersSupported()) return;
		Framebuffer screen = mc.getFramebuffer();
		if (name.equals(now) && on == screen && mc.gameRenderer.getShader() == effect) return;
		mc.gameRenderer.disableShader();
		now = name;
		on = screen;
		effect = null;
		if (name.isEmpty()) return;
		try {
			effect = new ShaderEffect(mc.getTextureManager(), new Files(mc.getResourceManager()), screen, new Identifier("epiclauncher", "shaders/post/" + name + ".json"));
			effect.setupDimensions(mc.width, mc.height);
		} catch (IOException | RuntimeException e) {
			Game.I.warn("Could not load the shader " + name, e);
			effect = null;
		}
		LookAccessor r = (LookAccessor) mc.gameRenderer;
		r.epic$effect(effect);
		r.epic$effectOn(true);
	}

	/** Without Fabric API, Minecraft does not look for files inside a mod. */
	private static final class Files implements ResourceManager {
		private final ResourceManager game;

		Files(ResourceManager game) { this.game = game; }

		@Override public Set<String> getAllNamespaces() { return game.getAllNamespaces(); }

		@Override public Resource getResource(Identifier id) throws IOException {
			InputStream in = !id.getPath().startsWith("shaders/") ? null : Looks.class.getResourceAsStream("/assets/" + id.getNamespace() + "/" + id.getPath());
			// resource packs may replace Minecraft's own shaders, ours have their own names
			return in != null && (id.getNamespace().equals("epiclauncher") || id.getPath().contains("epic_")) ? new File(id, in) : game.getResource(id);
		}

		@Override public List<Resource> getAllResources(Identifier id) throws IOException { return game.getAllResources(id); }
	}

	private static final class File implements Resource {
		private final Identifier id;
		private final InputStream in;

		File(Identifier id, InputStream in) {
			this.id = id;
			this.in = in;
		}

		@Override public Identifier getId() { return id; }

		@Override public InputStream getInputStream() { return in; }

		@Override public boolean hasMetadata() { return false; }

		@Override public <T extends ResourceMetadataProvider> T getMetadata(String key) { return null; }

		@Override public String getResourcePackName() { return "Epic Client"; }

		/** Part of Resource since 1.11. */
		public void close() throws IOException { in.close(); }
	}
}
