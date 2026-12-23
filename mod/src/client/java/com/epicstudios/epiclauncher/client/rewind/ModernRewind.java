package com.epicstudios.epiclauncher.client.rewind;

import com.epicstudios.epiclauncher.Bridge;
import com.epicstudios.epiclauncher.platform.Platform;
import com.epicstudios.epiclauncher.platform.RewindPlatform;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.file.Path;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;

/** Epic Rewind for Minecraft 1.21.11 and newer. */
public final class ModernRewind extends Rewind {
	private static final Minecraft mc = Minecraft.getInstance();

	@Override
	public Take recorder() {
		return Recorder.active();
	}

	@Override
	public void tick() {
		Recorder.tick(mc);
	}

	@Override
	public String gameVersion() {
		return SharedConstants.getCurrentVersion().name();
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
			Recorder last = Recorder.active();
			mc.disconnectFromWorld(ClientLevel.DEFAULT_QUIT_MESSAGE);
			Recorder.awaitSaved(last);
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
		RewindPlatform.renderFrame(mc.getDeltaTracker(), done);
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
}
