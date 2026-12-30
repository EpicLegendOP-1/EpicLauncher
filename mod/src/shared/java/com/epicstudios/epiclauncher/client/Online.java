package com.epicstudios.epiclauncher.client;

import com.epicstudios.epiclauncher.client.rewind.Rewind;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Asks Epic Studios something. On a PC the launcher passes it on (src/main/bridge.js), which also checks that the player
 * has accepted the privacy notice. The phone app has no launcher running next to the game, so the game asks itself; there
 * the app sets EPIC_NOTICE once its notice is accepted. Never call this on the game thread.
 */
@SuppressWarnings("deprecation") // the parser call that also exists in the Gson of Minecraft 1.8.9
public final class Online {
	private static final String SERVER = "https://epicstudios.vercel.app/api/launcher/";

	private Online() {}

	/** what: "logo", "messages" or "shop". asInstall: the answer depends on which install asks. */
	public static JsonObject send(String what, JsonObject body, boolean asInstall) throws IOException {
		if (Rewind.I != null && Rewind.I.launcher()) return Rewind.I.send("/" + what, bytes(body), "application/json");
		if (!"1".equals(System.getenv("EPIC_NOTICE"))) throw new IOException("Open Epic Client and try again.");
		if (asInstall) addInstall(body);
		HttpURLConnection c = (HttpURLConnection) new URL(SERVER + what).openConnection();
		c.setRequestMethod("POST");
		c.setConnectTimeout(10_000);
		c.setReadTimeout(10_000);
		c.setRequestProperty("Content-Type", "application/json");
		c.setDoOutput(true);
		try (OutputStream out = c.getOutputStream()) { out.write(bytes(body)); }
		boolean ok = c.getResponseCode() < 400;
		JsonObject answer;
		try (InputStream in = ok ? c.getInputStream() : c.getErrorStream()) {
			answer = in == null ? new JsonObject() : parse(read(in));
		} catch (RuntimeException e) {
			throw new IOException("Epic Studios sent an unexpected reply.", e);
		}
		if (!ok) throw new IOException(answer.has("error") ? answer.get("error").getAsString() : "Epic Studios answered " + c.getResponseCode() + ".");
		return answer;
	}

	/** The phone app's name for this install, from the file it also uses for its own reports. */
	private static void addInstall(JsonObject body) throws IOException {
		String file = System.getenv("EPIC_INSTALL_FILE");
		if (file == null || file.trim().isEmpty()) throw new IOException("Update Epic Client and try again.");
		Path path = Paths.get(file);
		JsonObject install = parse(new String(Files.readAllBytes(path), StandardCharsets.UTF_8));
		body.add("installId", install.get("installId"));
		body.add("secret", install.get("secret"));
	}

	private static byte[] bytes(JsonObject o) { return o.toString().getBytes(StandardCharsets.UTF_8); }

	private static String read(InputStream in) throws IOException {
		ByteArrayOutputStream all = new ByteArrayOutputStream();
		byte[] part = new byte[4096];
		for (int n; (n = in.read(part)) > 0; ) all.write(part, 0, n);
		return new String(all.toByteArray(), StandardCharsets.UTF_8);
	}

	private static JsonObject parse(String s) { return new JsonParser().parse(s).getAsJsonObject(); }
}
