package com.epicstudios.epiclauncher.platform;

import com.epicstudios.epiclauncher.client.Game;
import com.epicstudios.epiclauncher.client.mixin.LookAccessor;
import java.io.IOException;
import java.io.InputStream;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.metadata.MetadataSectionSerializer;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

/** Shows the world through one of our post effects, the way Minecraft does it while you look through a creeper. */
public final class Looks {
	private Looks() {}

	private static final Minecraft mc = Minecraft.getInstance();
	private static String now = "";
	private static PostChain effect;

	public static void set(String name) {
		if (name.isEmpty() && now.isEmpty() || name.equals(now) && mc.gameRenderer.currentEffect() == effect) return;
		mc.gameRenderer.shutdownEffect();
		now = name;
		effect = null;
		if (name.isEmpty()) return;
		try {
			effect = new PostChain(mc.getTextureManager(), new Files(mc.getResourceManager()), mc.getMainRenderTarget(), new ResourceLocation("epiclauncher", "shaders/post/" + name + ".json"));
			effect.resize(mc.getWindow().getWidth(), mc.getWindow().getHeight());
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

		@Override public Set<String> getNamespaces() { return game.getNamespaces(); }

		@Override public Resource getResource(ResourceLocation id) throws IOException {
			InputStream in = !id.getPath().startsWith("shaders/") ? null : Looks.class.getResourceAsStream("/assets/" + id.getNamespace() + "/" + id.getPath());
			// resource packs may replace Minecraft's own shaders, ours have their own names
			return in != null && (id.getNamespace().equals("epiclauncher") || id.getPath().contains("epic_")) ? new File(id, in) : game.getResource(id);
		}

		@Override public boolean hasResource(ResourceLocation id) { return game.hasResource(id); }

		@Override public List<Resource> getResources(ResourceLocation id) throws IOException { return game.getResources(id); }

		@Override public Collection<ResourceLocation> listResources(String folder, Predicate<String> want) { return game.listResources(folder, want); }

		@Override public Stream<PackResources> listPacks() { return game.listPacks(); }
	}

	private static final class File implements Resource {
		private final ResourceLocation id;
		private final InputStream in;

		File(ResourceLocation id, InputStream in) {
			this.id = id;
			this.in = in;
		}

		@Override public ResourceLocation getLocation() { return id; }

		@Override public InputStream getInputStream() { return in; }

		@Override public <T> T getMetadata(MetadataSectionSerializer<T> kind) { return null; }

		@Override public String getSourceName() { return "Epic Client"; }

		@Override public void close() throws IOException { in.close(); }
	}
}
