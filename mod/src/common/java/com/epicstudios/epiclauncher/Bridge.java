package com.epicstudios.epiclauncher;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Talks to the Epic Client that started this game. The launcher keeps the accounts
 * (and their Microsoft sign-in) and enforces its rules; the game only asks it.
 * The launcher writes its local port and a secret token to the file named by
 * EPIC_BRIDGE_FILE each time it starts, so this keeps working after a launcher update.
 */
public final class Bridge {
	public record Account(String id, String name, String type) {
		public boolean microsoft() {
			return "msa".equals(type);
		}
	}

	public record AccountList(String selected, List<Account> accounts) {
		public boolean hasMicrosoft() {
			return accounts.stream().anyMatch(Account::microsoft);
		}
	}

	public record Credentials(String name, String uuid, String accessToken, String type) {
		public boolean microsoft() {
			return "msa".equals(type);
		}
	}

	private static final Gson GSON = new Gson();
	private static final HttpClient HTTP = HttpClient.newBuilder()
		.proxy(HttpClient.Builder.NO_PROXY)
		.connectTimeout(Duration.ofSeconds(3))
		.build();

	private Bridge() {}

	public static boolean available() {
		return file() != null;
	}

	private static Path file() {
		String f = System.getenv("EPIC_BRIDGE_FILE");
		if (f == null || f.isBlank()) return null;
		Path p = Path.of(f);
		return Files.isRegularFile(p) ? p : null;
	}

	private static CompletableFuture<JsonElement> call(String method, String path, JsonObject body, Duration timeout) {
		return CompletableFuture.supplyAsync(() -> {
			Path f = file();
			if (f == null) throw new IllegalStateException("Start Minecraft from Epic Client to manage accounts here.");
			JsonObject cfg;
			try {
				cfg = JsonParser.parseString(Files.readString(f)).getAsJsonObject();
			} catch (Exception e) {
				throw new IllegalStateException("Epic Client is not running.");
			}
			return cfg;
		}).thenCompose(cfg -> {
			HttpRequest.Builder rb = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + cfg.get("port").getAsInt() + path))
				.timeout(timeout)
				.header("Authorization", "Bearer " + cfg.get("token").getAsString())
				.header("Content-Type", "application/json");
			rb.method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(GSON.toJson(body)));
			return HTTP.sendAsync(rb.build(), HttpResponse.BodyHandlers.ofString());
		}).handle((res, err) -> {
			if (err != null) {
				Throwable c = err.getCause() != null ? err.getCause() : err;
				if (c instanceof IllegalStateException) throw (IllegalStateException) c;
				throw new IllegalStateException("Could not reach Epic Client. Make sure it is still open.");
			}
			JsonObject o;
			try {
				o = JsonParser.parseString(res.body()).getAsJsonObject();
			} catch (Exception e) {
				throw new IllegalStateException("Epic Client sent an unexpected reply (" + res.statusCode() + ").");
			}
			if (o.has("error")) throw new IllegalStateException(o.get("error").getAsString());
			return o.get("data");
		});
	}

	/** Sends data to the launcher and waits for the answer. Not for the game thread. */
	public static JsonElement send(String path, byte[] body, String type) throws IOException {
		Path f = file();
		if (f == null) throw new IOException("Start Minecraft from Epic Client first.");
		try {
			JsonObject cfg = JsonParser.parseString(Files.readString(f)).getAsJsonObject();
			HttpRequest r = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + cfg.get("port").getAsInt() + path))
				.timeout(Duration.ofSeconds(60))
				.header("Authorization", "Bearer " + cfg.get("token").getAsString())
				.header("Content-Type", type)
				.method(body == null ? "GET" : "POST", body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofByteArray(body)).build();
			JsonObject o = JsonParser.parseString(HTTP.send(r, HttpResponse.BodyHandlers.ofString()).body()).getAsJsonObject();
			if (o.has("error")) throw new IOException(o.get("error").getAsString());
			return o.get("data");
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new IOException("Stopped.");
		} catch (RuntimeException e) {
			throw new IOException("Epic Client sent an unexpected reply.", e);
		} catch (java.net.ConnectException e) {
			throw new IOException("Could not reach Epic Client. Make sure it is still open.", e);
		}
	}

	private static AccountList parseList(JsonElement e) {
		JsonObject o = e.getAsJsonObject();
		List<Account> list = new ArrayList<>();
		JsonArray arr = o.getAsJsonArray("accounts");
		for (JsonElement a : arr) {
			JsonObject ao = a.getAsJsonObject();
			list.add(new Account(ao.get("id").getAsString(), ao.get("name").getAsString(), ao.get("type").getAsString()));
		}
		String sel = o.has("selected") && !o.get("selected").isJsonNull() ? o.get("selected").getAsString() : null;
		return new AccountList(sel, list);
	}

	public static CompletableFuture<AccountList> accounts() {
		return call("GET", "/accounts", null, Duration.ofSeconds(10)).thenApply(Bridge::parseList);
	}

	/** Opens the Microsoft sign-in window in the launcher; finishes when the player is done. */
	public static CompletableFuture<AccountList> addMicrosoft() {
		return call("POST", "/accounts/microsoft", new JsonObject(), Duration.ofMinutes(10)).thenApply(Bridge::parseList);
	}

	public static CompletableFuture<AccountList> addOffline(String name) {
		JsonObject b = new JsonObject();
		b.addProperty("name", name);
		return call("POST", "/accounts/offline", b, Duration.ofSeconds(10)).thenApply(Bridge::parseList);
	}

	public static CompletableFuture<AccountList> remove(String id) {
		JsonObject b = new JsonObject();
		b.addProperty("id", id);
		return call("POST", "/accounts/remove", b, Duration.ofSeconds(10)).thenApply(Bridge::parseList);
	}

	/** Selects the account in the launcher and returns fresh credentials for it. */
	public static CompletableFuture<Credentials> use(String id) {
		JsonObject b = new JsonObject();
		b.addProperty("id", id);
		return call("POST", "/accounts/use", b, Duration.ofSeconds(60)).thenApply(e -> {
			JsonObject o = e.getAsJsonObject();
			return new Credentials(o.get("name").getAsString(), o.get("uuid").getAsString(),
				o.get("accessToken").getAsString(), o.get("type").getAsString());
		});
	}
}
