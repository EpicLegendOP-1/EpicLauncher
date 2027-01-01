package com.epicstudios.epiclauncher.client.mods;

import com.epicstudios.epiclauncher.client.Game;
import com.epicstudios.epiclauncher.client.Key;
import com.epicstudios.epiclauncher.client.Module;
import com.epicstudios.epiclauncher.client.Setting;
import com.epicstudios.epiclauncher.client.rewind.Rewind;
import com.google.gson.JsonObject;
import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * After F2 the picture is in the clipboard, and a line in the chat offers to copy it again, open it, or upload it for a
 * link. Nothing is uploaded before the player asks for it. The launcher does the work (src/main/screenshots.js): Java's own
 * clipboard is switched off inside Minecraft.
 */
public final class Screenshots extends Module {
	private static final String TAG = "\u00a7d[Epic Client]\u00a7r ", COMMAND = "epicshot ";
	/** In the commands behind the words in the chat, so that a server can't make up such words. */
	private static final String SECRET = UUID.randomUUID().toString().replace("-", "");
	/** How long Minecraft may take to write the file. */
	private static final long WAIT = 20_000;

	private final Setting.Bool copy = bool("copy", "Copy every screenshot at once", true);
	private final Setting.Bool line = bool("line", "Show Copy, Open and Upload in the chat", true);
	private final Key uploadKey = key("shotupload", "Upload the last screenshot", Game.NONE);

	/** What to do on the game thread. */
	private final Queue<Runnable> todo = new ConcurrentLinkedQueue<Runnable>();
	/** The pictures of this game and the links they got; the commands in the chat have their number. */
	private final List<File> files = new ArrayList<File>();
	private final List<JsonObject> links = new ArrayList<JsonObject>();
	private volatile boolean uploading;
	/** When the newest link appeared. Its "Delete" can turn up right under the mouse that just clicked "Upload". */
	private long linkAt;

	public Screenshots() {
		super("screenshots", "Screenshots", "F2 also copies the screenshot, so you can paste it anywhere. Or upload it and send a link.", Category.UTILITY, "camera", true);
		action("upload", "Upload the last screenshot", "Upload", () -> upload(files.size() - 1));
	}

	/** Phones have no launcher next to the game, so this mod isn't there. */
	public static boolean possible() { return !"1".equals(System.getenv("EPIC_NOTICE")); }

	@Override public String status() { return "Uploaded screenshots are deleted after 7 days. Anyone with the link can see them."; }

	/** Minecraft is about to write a screenshot to this file. From any thread. */
	public void taken(File file) {
		if (!switchedOn() || Rewind.I == null || !Rewind.I.launcher()) return;
		work(() -> {
			if (!written(file)) return;
			String problem = null;
			if (copy.on()) {
				try {
					ask("copy", file);
				} catch (IOException e) {
					problem = e.getMessage();
				}
			}
			String wrong = problem;
			todo.add(() -> {
				files.add(file);
				int n = files.size() - 1;
				if (!line.on() || !Game.I.inWorld()) return;
				Game.I.tell(TAG + (wrong != null ? "\u00a7cNot copied:\u00a7r " + wrong : copy.on() ? "Screenshot copied. Paste it anywhere with Ctrl + V." : "Screenshot saved."),
					link(copy.on() && wrong == null ? "Copy again" : "Copy", "copy", n, "Copy the picture"), link("Open", "open", n, "Look at the picture"),
					link("Upload", "upload", n, "Makes a link that you can send to anyone.\nWhoever has it can see the picture.\nIt is deleted after 7 days."));
			});
		});
	}

	/** 20 times a second, also in menus. */
	public void always() {
		for (Runnable r = todo.poll(); r != null; r = todo.poll()) r.run();
	}

	@Override public void tick() {
		while (uploadKey.clicked()) upload(files.size() - 1);
	}

	private static String[] link(String word, String what, int n, String hint) { return new String[] {word, "/" + COMMAND + SECRET + " " + what + " " + n, hint}; }

	/** What the game is about to send, with or without the slash. True when it was a click on one of our words. */
	public boolean command(String text) {
		String s = text.startsWith("/") ? text.substring(1) : text;
		if (!s.startsWith(COMMAND + SECRET + " ")) return false;
		String[] a = s.substring(COMMAND.length() + SECRET.length() + 1).split(" ");
		int n = Integer.parseInt(a[1]);
		if (a[0].equals("upload")) upload(n);
		else if (a[0].equals("link")) copyLink(links.get(n));
		else if (a[0].equals("delete")) delete(links.get(n));
		else simple(a[0], files.get(n));
		return true;
	}

	private void simple(String what, File file) {
		work(() -> {
			try {
				ask(what, file);
				if (what.equals("copy")) say("Copied. Paste it with Ctrl + V.");
			} catch (IOException e) {
				say("\u00a7c" + e.getMessage());
			}
		});
	}

	private void upload(int n) {
		if (n < 0) {
			Game.I.tell(TAG + "Press F2 first. Your older screenshots are in Epic Client, under Screenshots of this version.");
			return;
		}
		if (uploading) return;
		uploading = true;
		File file = files.get(n);
		Game.I.tell(TAG + "Uploading...");
		work(() -> {
			try {
				JsonObject up = ask("upload", file);
				todo.add(() -> {
					links.add(up);
					linkAt = System.currentTimeMillis();
					int l = links.size() - 1;
					Game.I.tell(TAG + "Link copied: \u00a7b" + up.get("url").getAsString() + "\u00a7r (works for 7 days)",
						link("Copy link", "link", l, "Copy the link again"), link("Delete", "delete", l, "Deletes the picture from the internet.\nIt stays on your PC."));
				});
			} catch (IOException e) {
				say("\u00a7cNot uploaded:\u00a7r " + e.getMessage());
			} finally {
				uploading = false;
			}
		});
	}

	private void copyLink(JsonObject up) {
		Game.I.copy(up.get("url").getAsString());
		Game.I.tell(TAG + "Link copied.");
	}

	private void delete(JsonObject up) {
		if (System.currentTimeMillis() - linkAt < 1_500) return;
		work(() -> {
			try {
				JsonObject o = new JsonObject();
				o.addProperty("op", "remove");
				o.addProperty("id", up.get("id").getAsString());
				send(o);
				say("Deleted. The link stops working within 10 minutes.");
			} catch (IOException e) {
				say("\u00a7cNot deleted:\u00a7r " + e.getMessage());
			}
		});
	}

	private void say(String text) { todo.add(() -> Game.I.tell(TAG + text)); }

	// ---- other threads

	private static void work(Runnable r) {
		Thread t = new Thread(r, "Epic Client screenshots");
		t.setDaemon(true);
		t.start();
	}

	private static JsonObject ask(String op, File file) throws IOException {
		JsonObject o = new JsonObject();
		o.addProperty("op", op);
		o.addProperty("file", file.getCanonicalPath());
		return send(o);
	}

	private static JsonObject send(JsonObject o) throws IOException {
		return Rewind.I.send("/screenshot", o.toString().getBytes(StandardCharsets.UTF_8), "application/json");
	}

	/** Waits until the whole picture is there. */
	private static boolean written(File file) {
		long end = System.currentTimeMillis() + WAIT;
		try {
			while (!complete(file)) {
				if (System.currentTimeMillis() > end) return false;
				Thread.sleep(50);
			}
			return true;
		} catch (InterruptedException e) {
			return false;
		}
	}

	/** Every PNG ends with the same part, named IEND. */
	private static boolean complete(File file) {
		if (file.length() < 50) return false;
		try (RandomAccessFile f = new RandomAccessFile(file, "r")) {
			f.seek(f.length() - 8);
			return f.readInt() == 0x49454E44;
		} catch (IOException e) {
			return false; // still being written
		}
	}
}
