package com.epicstudios.epiclauncher.lock;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Locale;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Epic Client only turns on when its own launcher (PC or Android) started the game. The launcher passes a
 * fresh ticket in EPIC_TICKET for every start; src/main/ticket.js describes it. Without a good ticket none of
 * the mixins are applied (see LockPlugin) and the title screen only offers the download.
 */
public final class Lock {
	public static final String SITE = "https://epicstudios.vercel.app/epic-client.html";
	public static final String DOWNLOAD = "Download Epic Client";
	public static final String WHY = "Epic Client is off: it only works in its own launcher";

	private static final String KEY = "epic-client/start-ticket/6f1d0c52b98e4b7f9a3e";
	private static final long VALID_MS = 15 * 60_000L;
	/** For a clock that is corrected while the game starts. */
	private static final long EARLY_MS = 2 * 60_000L;

	private static final boolean OPEN = good(System.getenv("EPIC_TICKET"), System.currentTimeMillis());

	private Lock() {}

	public static boolean open() { return OPEN; }

	static boolean good(String ticket, long now) {
		if (ticket == null) return false;
		String[] part = ticket.trim().split("\\.");
		if (part.length != 4 || !part[0].equals("v1")) return false;
		try {
			long age = now - Long.parseLong(part[1]);
			if (age > VALID_MS || age < -EARLY_MS) return false;
			Mac mac = Mac.getInstance("HmacSHA256");
			mac.init(new SecretKeySpec(KEY.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
			StringBuilder hex = new StringBuilder();
			for (byte b : mac.doFinal((part[0] + "." + part[1] + "." + part[2]).getBytes(StandardCharsets.UTF_8))) hex.append(String.format("%02x", b & 0xFF));
			return MessageDigest.isEqual(hex.toString().getBytes(StandardCharsets.UTF_8), part[3].getBytes(StandardCharsets.UTF_8));
		} catch (Exception e) {
			return false;
		}
	}

	/** Opens the download page in the browser. */
	public static void download() {
		String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
		String[] cmd = os.contains("win") ? new String[] {"rundll32", "url.dll,FileProtocolHandler", SITE}
			: os.contains("mac") ? new String[] {"open", SITE} : new String[] {"xdg-open", SITE};
		try {
			new ProcessBuilder(cmd).start();
		} catch (Exception e) {
			System.out.println("[Epic Client] Download it from " + SITE);
		}
	}
}
