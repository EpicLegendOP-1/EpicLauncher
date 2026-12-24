package com.epicstudios.epiclauncher.client.rewind;

import com.epicstudios.epiclauncher.client.mixin.ChatAccessor;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import com.epicstudios.epiclauncher.client.Game;
import com.epicstudios.epiclauncher.client.mixin.GameAccessor;
import com.epicstudios.epiclauncher.client.mixin.WindowAccessor;
import com.epicstudios.epiclauncher.lite.Link;
import com.epicstudios.epiclauncher.platform.Game16;
import com.epicstudios.epiclauncher.platform.VideoFrames;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.client.gui.screens.GenericDirtMessageScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.TranslatableComponent;

/** Epic Rewind for Minecraft 1.16. */
public final class Rewind16 extends Rewind {
	private static final Minecraft mc = Minecraft.getInstance();

	@Override
	public String screenKind(Object s) {
		if (s instanceof CreativeModeInventoryScreen) return "creative";
		if (s instanceof InventoryScreen) return "inventory";
		if (s instanceof AbstractContainerScreen) return "container";
		if (s instanceof PauseScreen) return "pause";
		if (s instanceof ChatScreen) return "chat:" + ((ChatAccessor) s).epic$input().getValue();
		return "other:" + ((Screen) s).getTitle().getString();
	}

	@Override
	public float[] mouse() {
		return new float[] {Game16.mouseX() / mc.getWindow().getGuiScaledWidth(), Game16.mouseY() / mc.getWindow().getGuiScaledHeight()};
	}

	@Override
	public Take recorder() {
		return Session.active();
	}

	@Override
	public void tick() {
		Recorder.tick(mc);
	}

	@Override
	public String gameVersion() {
		return Game.I.version();
	}

	@Override
	public Path gameDir() {
		return mc.gameDirectory.toPath();
	}

	@Override
	public void openFolder(Path folder) {
		Util.getPlatform().openFile(folder.toFile());
	}

	@Override
	public Object leaveWorld() {
		if (mc.level != null) {
			Session last = Session.active();
			quitWorld();
			Session.awaitSaved(last);
		}
		return mc.screen;
	}

	public static void quitWorld() {
		boolean local = mc.isLocalServer();
		mc.level.disconnect();
		if (local) mc.clearLevel(new GenericDirtMessageScreen(new TranslatableComponent("menu.savingLevel")));
		else mc.clearLevel();
		mc.setScreen(new TitleScreen());
	}

	@Override
	public Playback open(Recording r, Project p) {
		Exporter.timer((ReplayTimer) ((GameAccessor) mc).epic$timer());
		return new Replay(r, p);
	}

	@Override
	public void renderSize(int width, int height) {
		// the window itself keeps its size
		((WindowAccessor) (Object) mc.getWindow()).epic$width(width);
		((WindowAccessor) (Object) mc.getWindow()).epic$height(height);
		mc.resizeDisplay();
	}

	@Override
	public void renderFrame(Done done) {
		RenderTarget target = mc.getMainRenderTarget();
		RenderSystem.pushMatrix();
		target.bindWrite(true);
		RenderSystem.clear(16640, Minecraft.ON_OSX);
		RenderSystem.enableTexture();
		RenderSystem.enableCull();
		mc.gameRenderer.render(mc.getFrameTime(), Util.getNanos(), true);
		target.bindWrite(true);
		if (done != null) VideoFrames.start(target.width, target.height, done);
		target.unbindWrite();
		RenderSystem.popMatrix();
	}

	@Override
	public void pump() {
		VideoFrames.next();
	}

	@Override
	public boolean worldReady() {
		return mc.levelRenderer.hasRenderedAllChunks();
	}

	@Override
	public void exportEnded() {
		mc.levelRenderer.resize(mc.getWindow().getWidth(), mc.getWindow().getHeight());
		VideoFrames.end();
	}

	@Override
	public void quiet() {
		mc.getSoundManager().stop();
	}

	@Override
	public void preview(int[] argb, int width, int height) {
		VideoFrames.preview(argb, width, height);
	}

	@Override
	public boolean launcher() {
		return Link.available();
	}

	@Override
	public JsonObject send(String path, byte[] body, String type) throws IOException {
		JsonElement e = Link.send(path, body, type);
		return e != null && e.isJsonObject() ? e.getAsJsonObject() : new JsonObject();
	}

	// ---- resource packs ----

	/** How everything was before the first change; null while nothing is changed. */
	private List<String> packsBefore, optionsBefore, oldPacksBefore;

	@Override
	public List<String> packs() {
		List<String> out = new ArrayList<>();
		for (String id : mc.getResourcePackRepository().getSelectedIds()) if (id.startsWith("file/")) out.add(id.substring(5));
		return out;
	}

	@Override
	public void packs(List<String> files) {
		if (files == null && packsBefore == null) return;
		PackRepository all = mc.getResourcePackRepository();
		List<String> was = new ArrayList<>(all.getSelectedIds()), want;
		if (files == null) {
			want = packsBefore;
			packsBefore = null;
			// Minecraft turns every pack off, for good, when one of them can't be loaded
			if (!mc.options.resourcePacks.equals(optionsBefore)) {
				mc.options.resourcePacks = optionsBefore;
				mc.options.incompatibleResourcePacks = oldPacksBefore;
				mc.options.save();
			}
		} else {
			if (packsBefore == null) {
				packsBefore = was;
				optionsBefore = new ArrayList<>(mc.options.resourcePacks);
				oldPacksBefore = new ArrayList<>(mc.options.incompatibleResourcePacks);
			}
			want = new ArrayList<>();
			for (String id : packsBefore) if (!id.startsWith("file/")) want.add(id);
			for (String f : files) want.add("file/" + f);
		}
		all.reload(); // finds new files
		all.setSelected(want);
		if (!was.equals(new ArrayList<>(all.getSelectedIds()))) mc.reloadResourcePacks();
	}

	@Override
	public boolean loading() {
		return mc.getOverlay() != null;
	}

	/** Here the loading screen closes on its own. */
	@Override
	public void tickLoading() {}
}
