package com.epicstudios.epiclauncher.client.rewind;

import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

/** What Epic Rewind needs from Minecraft. Implemented once per family of versions. */
public abstract class Rewind {
	/** Null in versions without Epic Rewind. */
	public static Rewind I;

	/** The session that is being recorded. */
	public interface Take {
		boolean clipping();

		int clipTicks();

		void startClip();

		void stopClip();

		/** Saves the last few seconds. Returns how many ticks were kept. */
		int clipLast(int ticks);

		void mark();

		void close();
	}

	/** A finished picture: one int per pixel, red in the lowest byte. */
	public interface Pixels {
		void read(int first, int[] into, int count);

		/** True when the first row is the bottom one. */
		boolean upsideDown();

		void close();
	}

	public interface Done {
		void picture(Pixels p);
	}

	/** True while a recording is open in the editor. */
	public static boolean playing() {
		return Playback.active() != null;
	}

	/** What kind of Minecraft screen this is: "inventory", "creative", "container", "pause", "chat:the text", or "other:its title". */
	public abstract String screenKind(Object screen);

	/** Where the mouse is, from 0 to 1 across the window. */
	public abstract float[] mouse();

	/** Null while nothing is recorded. */
	public abstract Take recorder();

	/** Stores what the player does in this tick. */
	public abstract void tick();

	public abstract String gameVersion();

	public abstract Path gameDir();

	public abstract void openFolder(Path folder);

	/** Leaves the world, waits until its recording is saved, and returns the menu to go back to. */
	public abstract Object leaveWorld();

	public abstract Playback open(Recording r, Project p) throws IOException;

	// ---- export ----

	/** Changes the size everything is drawn at; the window itself keeps its size. */
	public abstract void renderSize(int width, int height);

	/** Draws one frame without showing it and hands over the picture, unless "done" is null. */
	public abstract void renderFrame(Done done);

	/** Lets the graphics card hand over finished pictures. */
	public abstract void pump();

	/** False while parts of the visible world are still being built. */
	public abstract boolean worldReady();

	/** The world goes back to the window's size. */
	public abstract void exportEnded();

	/** Ends every sound the game is playing. */
	public abstract void quiet();

	/** Shows a small picture (0xAARRGGBB) with Gfx.preview(). */
	public abstract void preview(int[] argb, int width, int height);

	/** True when the launcher is open and can encode videos. */
	public abstract boolean launcher();

	/** Asks the launcher something. No body means a plain question. */
	public abstract JsonObject send(String path, byte[] body, String type) throws IOException;

	// ---- resource packs ----

	/** File names of the resource packs from the player's folder that are on, the strongest last. */
	public abstract List<String> packs();

	/**
	 * Turns on these packs instead, or the player's own ones again for null. The player's choice in Minecraft's
	 * options stays as it is.
	 */
	public abstract void packs(List<String> files);

	/** True while Minecraft loads resource packs, with its loading screen over everything. */
	public abstract boolean loading();

	/** The loading screen only goes on and closes in game ticks, which a paused replay doesn't have. */
	public abstract void tickLoading();
}
