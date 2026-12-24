package com.epicstudios.epiclauncher.client.rewind;

import com.epicstudios.epiclauncher.client.mixin.ChatAccessor;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import com.epicstudios.epiclauncher.Bridge;
import com.epicstudios.epiclauncher.platform.Api;
import com.epicstudios.epiclauncher.platform.Platform;
import com.epicstudios.epiclauncher.platform.RewindPlatform;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.server.packs.repository.PackRepository;

/** Epic Rewind for Minecraft 1.21 and newer. */
public final class ModernRewind extends Rewind {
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
		return new float[] {Api.mouseX() / mc.getWindow().getGuiScaledWidth(), Api.mouseY() / mc.getWindow().getGuiScaledHeight()};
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
		return Api.version();
	}

	@Override
	public Path gameDir() {
		return mc.gameDirectory.toPath();
	}

	@Override
	public void openFolder(Path folder) {
		RewindPlatform.openFolder(folder);
	}

	@Override
	public Object leaveWorld() {
		if (mc.level != null) {
			Session last = Session.active();
			Api.quitWorld();
			Session.awaitSaved(last);
		}
		return Platform.screen();
	}

	@Override
	public Playback open(Recording r, Project p) {
		return new Replay(r, p);
	}

	@Override
	public void renderSize(int width, int height) {
		RewindPlatform.renderSize(width, height);
	}

	@Override
	public void renderFrame(Done done) {
		RewindPlatform.renderFrame(Api.timer(), done);
	}

	@Override
	public void pump() {
		RewindPlatform.pump();
	}

	@Override
	public boolean worldReady() {
		return RewindPlatform.worldReady();
	}

	@Override
	public void exportEnded() {
		mc.levelRenderer.resize(mc.getWindow().getWidth(), mc.getWindow().getHeight());
		RewindPlatform.exportEnded();
	}

	@Override
	public void quiet() {
		mc.getSoundManager().stop();
	}

	@Override
	public void preview(int[] argb, int width, int height) {
		RewindPlatform.preview(argb, width, height);
	}

	@Override
	public boolean launcher() {
		return Bridge.available();
	}

	@Override
	public JsonObject send(String path, byte[] body, String type) throws IOException {
		JsonElement e = Bridge.send(path, body, type);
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
		return Platform.loading();
	}

	@Override
	public void tickLoading() {
		Platform.tickLoading();
	}
}
