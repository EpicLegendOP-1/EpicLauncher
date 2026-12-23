package com.epicstudios.epiclauncher.lite;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.ConnectException;
import java.net.HttpURLConnection;
import java.net.Proxy;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Java 8 client for the launcher's local account bridge (same protocol as the modern mod's Bridge):
 * EPIC_BRIDGE_FILE names a json file with {port, token}; requests carry "Authorization: Bearer token";
 * replies are {data} or {error}.
 */
public final class Link {
	public static final class Account {
		public final String id, name, type;
		Account(String id, String name, String type) { this.id = id; this.name = name; this.type = type; }
		public boolean microsoft() { return "msa".equals(type); }
	}

	public static final class Accounts {
		public final String selected;
		public final List<Account> list;
		Accounts(String selected, List<Account> list) { this.selected = selected; this.list = list; }
		public boolean hasMicrosoft() { for (Account a : list) if (a.microsoft()) return true; return false; }
	}

	public static final class Creds {
		public final String name, uuid, accessToken, type;
		Creds(String name, String uuid, String accessToken, String type) { this.name = name; this.uuid = uuid; this.accessToken = accessToken; this.type = type; }
		public boolean microsoft() { return "msa".equals(type); }
		/** uuid with dashes */
		public String dashed() {
			String u = uuid.replace("-", "");
			if (u.length() != 32) return uuid;
			return u.substring(0, 8) + "-" + u.substring(8, 12) + "-" + u.substring(12, 16) + "-" + u.substring(16, 20) + "-" + u.substring(20);
		}
	}

	private Link() {}

	private static File file() {
		String f = System.getenv("EPIC_BRIDGE_FILE");
		if (f == null || f.trim().isEmpty()) return null;
		File p = new File(f);
		return p.isFile() ? p : null;
	}

	public static boolean available() { return file() != null; }

	@SuppressWarnings("deprecation")
	private static JsonElement parse(String s) { return new JsonParser().parse(s); }

	private static JsonElement call(String method, String path, JsonObject body, int timeoutMs) {
		File f = file();
		if (f == null) throw new IllegalStateException("Start Minecraft from Epic Client to manage accounts here.");
		JsonObject cfg;
		try {
			cfg = parse(new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8)).getAsJsonObject();
		} catch (Exception e) {
			throw new IllegalStateException("Epic Client is not running.");
		}
		String reply;
		int code;
		try {
			URL url = new URL("http://127.0.0.1:" + cfg.get("port").getAsInt() + path);
			HttpURLConnection c = (HttpURLConnection) url.openConnection(Proxy.NO_PROXY);
			c.setRequestMethod(method);
			c.setConnectTimeout(3000);
			c.setReadTimeout(timeoutMs);
			c.setRequestProperty("Authorization", "Bearer " + cfg.get("token").getAsString());
			c.setRequestProperty("Content-Type", "application/json");
			if (body != null) {
				c.setDoOutput(true);
				OutputStream os = c.getOutputStream();
				os.write(body.toString().getBytes(StandardCharsets.UTF_8));
				os.close();
			}
			code = c.getResponseCode();
			reply = new String(read(code >= 400 ? c.getErrorStream() : c.getInputStream()), StandardCharsets.UTF_8);
		} catch (Exception e) {
			throw new IllegalStateException("Could not reach Epic Client. Make sure it is still open.");
		}
		JsonObject o;
		try {
			o = parse(reply).getAsJsonObject();
		} catch (Exception e) {
			throw new IllegalStateException("Epic Client sent an unexpected reply (" + code + ").");
		}
		if (o.has("error")) throw new IllegalStateException(o.get("error").getAsString());
		return o.get("data");
	}

	/** Sends data to the launcher (or asks it something, without a body) and waits. Not for the game thread. */
	public static JsonElement send(String path, byte[] body, String type) throws IOException {
		File f = file();
		if (f == null) throw new IOException("Start Minecraft from Epic Client first.");
		try {
			JsonObject cfg = parse(new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8)).getAsJsonObject();
			HttpURLConnection c = (HttpURLConnection) new URL("http://127.0.0.1:" + cfg.get("port").getAsInt() + path).openConnection(Proxy.NO_PROXY);
			c.setRequestMethod(body == null ? "GET" : "POST");
			c.setConnectTimeout(3000);
			c.setReadTimeout(60000);
			c.setRequestProperty("Authorization", "Bearer " + cfg.get("token").getAsString());
			c.setRequestProperty("Content-Type", type);
			if (body != null) {
				c.setDoOutput(true);
				c.setFixedLengthStreamingMode(body.length);
				OutputStream os = c.getOutputStream();
				os.write(body);
				os.close();
			}
			JsonObject o = parse(new String(read(c.getResponseCode() >= 400 ? c.getErrorStream() : c.getInputStream()), StandardCharsets.UTF_8)).getAsJsonObject();
			if (o.has("error")) throw new IOException(o.get("error").getAsString());
			return o.get("data");
		} catch (ConnectException e) {
			throw new IOException("Could not reach Epic Client. Make sure it is still open.", e);
		} catch (RuntimeException e) {
			throw new IOException("Epic Client sent an unexpected reply.", e);
		}
	}

	private static byte[] read(InputStream in) throws IOException {
		ByteArrayOutputStream bo = new ByteArrayOutputStream();
		if (in != null) {
			byte[] buf = new byte[4096];
			int n;
			while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
			in.close();
		}
		return bo.toByteArray();
	}

	private static Accounts parseList(JsonElement e) {
		JsonObject o = e.getAsJsonObject();
		List<Account> list = new ArrayList<Account>();
		JsonArray arr = o.getAsJsonArray("accounts");
		for (JsonElement a : arr) {
			JsonObject ao = a.getAsJsonObject();
			list.add(new Account(ao.get("id").getAsString(), ao.get("name").getAsString(), ao.get("type").getAsString()));
		}
		String sel = o.has("selected") && !o.get("selected").isJsonNull() ? o.get("selected").getAsString() : null;
		return new Accounts(sel, list);
	}

	private interface Call<T> { T run(); }

	private static <T> CompletableFuture<T> async(final Call<T> c) {
		final CompletableFuture<T> f = new CompletableFuture<T>();
		Thread t = new Thread(new Runnable() {
			public void run() {
				try { f.complete(c.run()); } catch (Throwable e) { f.completeExceptionally(e); }
			}
		}, "Epic Client bridge");
		t.setDaemon(true);
		t.start();
		return f;
	}

	private static JsonObject obj(String k, String v) {
		JsonObject o = new JsonObject();
		if (k != null) o.addProperty(k, v);
		return o;
	}

	public static CompletableFuture<Accounts> accounts() {
		return async(new Call<Accounts>() { public Accounts run() { return parseList(call("GET", "/accounts", null, 10000)); } });
	}

	public static CompletableFuture<Accounts> addMicrosoft() {
		return async(new Call<Accounts>() { public Accounts run() { return parseList(call("POST", "/accounts/microsoft", obj(null, null), 600000)); } });
	}

	public static CompletableFuture<Accounts> addOffline(final String name) {
		return async(new Call<Accounts>() { public Accounts run() { return parseList(call("POST", "/accounts/offline", obj("name", name), 10000)); } });
	}

	public static CompletableFuture<Accounts> remove(final String id) {
		return async(new Call<Accounts>() { public Accounts run() { return parseList(call("POST", "/accounts/remove", obj("id", id), 10000)); } });
	}

	public static CompletableFuture<Creds> use(final String id) {
		return async(new Call<Creds>() {
			public Creds run() {
				JsonObject o = call("POST", "/accounts/use", obj("id", id), 60000).getAsJsonObject();
				return new Creds(o.get("name").getAsString(), o.get("uuid").getAsString(), o.get("accessToken").getAsString(), o.get("type").getAsString());
			}
		});
	}
}
