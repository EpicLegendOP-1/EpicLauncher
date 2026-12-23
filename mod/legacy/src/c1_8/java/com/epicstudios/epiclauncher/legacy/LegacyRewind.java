package com.epicstudios.epiclauncher.legacy;

import com.epicstudios.epiclauncher.client.Game;
import com.epicstudios.epiclauncher.client.Page;
import com.epicstudios.epiclauncher.client.rewind.Exporter;
import com.epicstudios.epiclauncher.client.rewind.Playback;
import com.epicstudios.epiclauncher.client.rewind.Project;
import com.epicstudios.epiclauncher.client.rewind.Recording;
import com.epicstudios.epiclauncher.client.rewind.ReplayTimer;
import com.epicstudios.epiclauncher.client.rewind.Rewind;
import com.epicstudios.epiclauncher.client.rewind.Session;
import com.epicstudios.epiclauncher.legacy.mixin.ChunkBuilderAccessor;
import com.epicstudios.epiclauncher.legacy.mixin.ClientTickAccessor;
import com.epicstudios.epiclauncher.legacy.mixin.WorldRendererAccessor;
import com.epicstudios.epiclauncher.lite.Link;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.GlStateManager;
import java.io.IOException;
import java.nio.file.Path;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.util.Util;

/** Epic Rewind for Minecraft 1.8.9. */
public final class LegacyRewind extends Rewind {
	/** The picture video frames are drawn into; the window keeps its own. */
	private Framebuffer video, window;

	private static MinecraftClient mc() { return MinecraftClient.getInstance(); }

	@Override public Take recorder() { return Session.active(); }

	@Override public void tick() { LegacyRecorder.tick(mc()); }

	@Override public String gameVersion() { return "1.8.9"; }

	@Override public Path gameDir() { return mc().runDirectory.toPath(); }

	@Override
	public void openFolder(Path folder) {
		Util.OperatingSystem os = Util.getOperatingSystem();
		String app = os == Util.OperatingSystem.WINDOWS ? "explorer" : os == Util.OperatingSystem.MACOS ? "open" : "xdg-open";
		try {
			new ProcessBuilder(app, folder.toString()).start();
		} catch (IOException e) {
			Game.I.warn("Could not open " + folder, e);
		}
	}

	@Override
	public Object leaveWorld() {
		MinecraftClient mc = mc();
		if (mc.world != null) {
			Session last = Session.active();
			mc.world.disconnect();
			mc.connect(null);
			if (last != null) last.close();
			Session.awaitSaved(last);
		}
		return new TitleScreen();
	}

	@Override
	public Playback open(Recording r, Project p) {
		MinecraftClient mc = mc();
		Exporter.timer((ReplayTimer) ((ClientTickAccessor) mc).epic$ticker());
		if (!mc.options.fbo) {
			// videos are drawn off screen
			mc.options.fbo = true;
			((ClientTickAccessor) mc).epic$resize();
		}
		return new LegacyReplay(r, p, (Page) Game.I.screen());
	}

	// ---- export ----

	@Override
	public void renderSize(int width, int height) {
		MinecraftClient mc = mc();
		if (window == null) {
			window = mc.getFramebuffer();
			if (video == null) video = new Framebuffer(width, height, true);
			else if (video.viewportWidth != width || video.viewportHeight != height) video.resize(width, height);
			((ClientTickAccessor) mc).epic$fbo(video);
		} else {
			((ClientTickAccessor) mc).epic$fbo(window);
			window = null;
		}
		mc.width = width;
		mc.height = height;
	}

	@Override
	public void renderFrame(Done done) {
		MinecraftClient mc = mc();
		GlStateManager.pushMatrix();
		video.bind(true);
		GlStateManager.clear(16640);
		GlStateManager.enableTexture();
		mc.gameRenderer.render(((ClientTickAccessor) mc).epic$ticker().tickDelta, System.nanoTime());
		video.bind(false);
		if (done != null) Readback.start(video.viewportWidth, video.viewportHeight, done);
		video.unbind();
		GlStateManager.popMatrix();
	}

	@Override public void pump() { Readback.next(); }

	@Override
	public boolean worldReady() {
		WorldRendererAccessor w = (WorldRendererAccessor) mc().worldRenderer;
		ChunkBuilderAccessor b = (ChunkBuilderAccessor) w.epic$builder();
		return w.epic$rebuild().isEmpty() && b.epic$queue().isEmpty() && b.epic$buffers().size() >= 5 && b.epic$uploads().isEmpty();
	}

	@Override
	public void exportEnded() {
		Readback.end();
		if (video != null) video.delete();
		video = null;
	}

	@Override public void preview(int[] argb, int width, int height) { Tex.preview(argb, width, height); }

	// ---- the launcher ----

	@Override public boolean launcher() { return Link.available(); }

	@Override
	public JsonObject send(String path, byte[] body, String type) throws IOException {
		JsonElement e = Link.send(path, body, type);
		return e != null && e.isJsonObject() ? e.getAsJsonObject() : new JsonObject();
	}
}
