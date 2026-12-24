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
import com.epicstudios.epiclauncher.legacy.mixin.ChatAccessor;
import com.epicstudios.epiclauncher.legacy.mixin.ClientTickAccessor;
import com.epicstudios.epiclauncher.legacy.mixin.WorldRendererAccessor;
import com.epicstudios.epiclauncher.lite.Link;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.GlStateManager;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.ingame.CreativeInventoryScreen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.util.OperatingSystem;
import net.minecraft.util.Util;
import net.minecraft.client.class_1659;
import net.minecraft.client.resource.ResourcePackLoader;
import org.lwjgl.input.Mouse;

/** Epic Rewind for Minecraft 1.7.10. */
public final class LegacyRewind extends Rewind {
	/** The picture video frames are drawn into; the window keeps its own. */
	private Framebuffer video, window;

	private static MinecraftClient mc() { return MinecraftClient.getInstance(); }

	@Override public String screenKind(Object s) {
		if (s instanceof CreativeInventoryScreen) return "creative";
		if (s instanceof InventoryScreen) return "inventory";
		if (s instanceof HandledScreen) return "container";
		if (s instanceof GameMenuScreen) return "pause";
		if (s instanceof ChatScreen) return "chat:" + ((ChatAccessor) s).epic$field().getText();
		return "other:" + s.getClass().getSimpleName().replaceAll("^class_.*|Screen$", "").replaceAll("(?<=[a-z])(?=[A-Z])", " ");
	}

	@Override public float[] mouse() { return new float[] {Mouse.getX() / (float) mc().width, 1 - (Mouse.getY() + 1) / (float) mc().height}; }

	@Override public Take recorder() { return Session.active(); }

	@Override public void tick() { LegacyRecorder.tick(mc()); }

	@Override public String gameVersion() { return Game.I.version(); }

	@Override public Path gameDir() { return mc().runDirectory.toPath(); }

	@Override
	public void openFolder(Path folder) {
		OperatingSystem os = Util.method_6318();
		String app = os == OperatingSystem.WINDOWS ? "explorer" : os == OperatingSystem.OSX ? "open" : "xdg-open";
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
		mc.gameRenderer.renderGui(((ClientTickAccessor) mc).epic$ticker().tickDelta);
		video.bind(false);
		if (done != null) Readback.start(video.viewportWidth, video.viewportHeight, done);
		video.unbind();
		GlStateManager.popMatrix();
	}

	@Override public void pump() { Readback.next(); }

	@Override
	public boolean worldReady() {
		// this Minecraft builds its chunks between two frames, a few at a time; while a video waits there is no hurry to draw
		long end = System.nanoTime() + 20_000_000;
		while (!built()) {
			if (System.nanoTime() > end) return false;
			mc().worldRenderer.method_1375(mc().field_6279, false);
		}
		return true;
	}

	/** Whether every part of the world in view is there; the others wait until the camera sees them. */
	private static boolean built() {
		for (Object o : ((WorldRendererAccessor) mc().worldRenderer).epic$rebuild()) if (o != null && ((BufferBuilder) o).field_1790) return false;
		return true;
	}

	@Override
	public void exportEnded() {
		Readback.end();
		if (video != null) video.delete();
		video = null;
	}

	@Override public void quiet() { mc().getSoundManager().stopAll(); }

	@Override public void preview(int[] argb, int width, int height) { Tex.preview(argb, width, height); }

	// ---- the launcher ----

	@Override public boolean launcher() { return Link.available(); }

	@Override
	public JsonObject send(String path, byte[] body, String type) throws IOException {
		JsonElement e = Link.send(path, body, type);
		return e != null && e.isJsonObject() ? e.getAsJsonObject() : new JsonObject();
	}

	// ---- resource packs ----

	/** The packs that were on before the first change; null while nothing is changed. */
	private List<String> packsBefore, optionsBefore;

	@Override
	public List<String> packs() {
		List<String> out = new ArrayList<String>();
		for (Object o : mc().getResourcePackLoader().getSelectedResourcePacks()) out.add(((class_1659) o).method_5914());
		return out;
	}

	@Override
	@SuppressWarnings("unchecked")
	public void packs(List<String> files) {
		if (files == null && packsBefore == null) return;
		MinecraftClient mc = mc();
		ResourcePackLoader all = mc.getResourcePackLoader();
		List<String> was = packs(), want = files == null ? packsBefore : files;
		if (files != null && packsBefore == null) {
			packsBefore = was;
			optionsBefore = new ArrayList<String>(mc.options.resourcePacks);
		}
		if (files == null) {
			packsBefore = null;
			// Minecraft turns every pack off, for good, when one of them can't be loaded
			if (!mc.options.resourcePacks.equals(optionsBefore)) {
				mc.options.resourcePacks.clear();
				mc.options.resourcePacks.addAll(optionsBefore);
				mc.options.save();
			}
		}
		all.initResourcePacks(); // finds new files
		List<Object> on = new ArrayList<Object>();
		for (String f : want) for (Object o : all.getAvailableResourcePacks()) if (((class_1659) o).method_5914().equals(f)) on.add(o);
		all.setSelectedResourcePacks(on);
		if (!was.equals(packs())) mc.reloadResources();
	}

	/** These versions stand still while they load. */
	@Override public boolean loading() { return false; }

	@Override public void tickLoading() {}
}
