package com.epicstudios.epiclauncher.client.mods;

import com.epicstudios.epiclauncher.client.ClientConfig;
import com.epicstudios.epiclauncher.client.Epyc;
import com.epicstudios.epiclauncher.client.Game;
import com.epicstudios.epiclauncher.client.Module;
import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.client.Setting;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * A pet that follows the player. It is only drawn: the game and the server don't know it, so it can't be hit, push anybody or stop
 * an arrow. Which one it is stands in epic-pet.json, which the launcher writes too. Epic Logo tells the others on a server about it,
 * and every game moves the pets it sees by itself.
 */
@SuppressWarnings("deprecation") // the parser call that also exists in the Gson of Minecraft 1.8.9
public final class Pets extends Module {
	/** Draws the sides of one pet: corners like in PetArt up to end, seen from the camera. From glowFrom on they shine in the dark. The place in the world is for its light. */
	public interface Painter {
		void pet(Object texture, float[] corners, int glowFrom, int end, double x, double y, double z);
	}

	/** Pets further away than this aren't drawn, and never more than MOST. */
	private static final double FAR = 48;
	private static final int MOST = 30;

	private final Setting.Bool others = bool("others", "Show pets of other players", true);
	private final Setting.Choice place = choice("place", "Where your pet walks", 0, "Beside you", "Behind you", "In front of you");

	private PetArt mine;
	private long read = -1;
	private int ticks;
	private final Map<UUID, Follower> here = new HashMap<UUID, Follower>();

	public Pets() { super("pets", "Pets", "A pet that follows you, in fights too. Other Epic Client players see it.", Category.VISUAL, "paw", true); }

	// ---- which one ----

	/** The pet that follows the player, or null. One that isn't paid for doesn't count. */
	public PetArt mine() { return mine != null && Epyc.pet(mine) == 0 ? mine : null; }

	/** What the others are told: the name of the pet, or null. */
	String shown() {
		PetArt p = switchedOn() ? mine() : null;
		return p == null ? null : p.id;
	}

	/** Takes this pet along, or none (null). */
	public void take(PetArt p) {
		mine = p;
		JsonObject o = new JsonObject();
		if (p != null) o.addProperty("pet", p.id);
		Path f = file();
		try {
			Files.createDirectories(f.getParent());
			Files.write(f, o.toString().getBytes(StandardCharsets.UTF_8));
			read = Files.getLastModifiedTime(f).toMillis();
		} catch (IOException e) {
			Game.I.warn("could not save the pet", e);
		}
	}

	private static Path file() { return ClientConfig.beside("epic-pet.json"); }

	/** Reads the choice again if the launcher changed it. */
	public void update() {
		Path f = file();
		try {
			long at = Files.isRegularFile(f) ? Files.getLastModifiedTime(f).toMillis() : 0;
			if (at == read) return;
			read = at;
			JsonObject o = at == 0 ? new JsonObject() : new JsonParser().parse(new String(Files.readAllBytes(f), StandardCharsets.UTF_8)).getAsJsonObject();
			mine = o.has("pet") && o.get("pet").isJsonPrimitive() ? PetArt.find(o.get("pet").getAsString()) : null;
		} catch (IOException | RuntimeException e) {
			Game.I.warn("could not read the pet", e);
		}
	}

	@Override public String status() {
		PetArt p = mine();
		return p == null ? "No pet follows you. Click one of yours to take it with you." : p.name + " follows you. Click it again to turn it off.";
	}

	// ---- how they walk ----

	/** Every tick, also in menus, in replays and while the mod is off. */
	public void clock() {
		if (++ticks % 5 == 0) update();
		UUID self = Game.I.inWorld() && enabled() ? Game.I.playerId() : null;
		if (self == null) {
			here.clear();
			return;
		}
		for (Follower f : here.values()) f.seen = false;
		double[] me = Game.I.body(self), eye = Game.I.camera();
		if (me == null && Game.I.screen() != null && Game.I.singleplayer()) return; // the game is paused
		PetArt own = mine();
		if (own != null && me != null) step(self, own, me, place.is(1) ? 1 : place.is(2) ? 2 : 0);
		if (others.on()) for (Map.Entry<UUID, String> e : Modules.LOGO.pets().entrySet()) {
			if (here.size() >= MOST && !here.containsKey(e.getKey())) continue;
			PetArt art = e.getKey().equals(self) ? null : PetArt.find(e.getValue());
			double[] body = art == null ? null : Game.I.body(e.getKey());
			if (body == null || Math.abs(body[0] - eye[0]) > FAR || Math.abs(body[1] - eye[1]) > FAR || Math.abs(body[2] - eye[2]) > FAR) continue;
			step(e.getKey(), art, body, 0);
		}
		for (Iterator<Follower> i = here.values().iterator(); i.hasNext();) if (!i.next().seen) i.remove();
	}

	private void step(UUID player, PetArt art, double[] body, int place) {
		if (!art.ready()) return;
		Follower f = here.get(player);
		if (f == null || f.art != art) here.put(player, f = new Follower(art));
		f.seen = true;
		f.tick(body, place);
	}

	/** How bright a side is, for versions that don't light it by themselves: like Minecraft lights its animals. */
	public static float shade(float nx, float ny, float nz) {
		float one = 0.1617f * nx + 0.8085f * ny - 0.566f * nz, two = -0.1617f * nx + 0.8085f * ny + 0.566f * nz;
		return Math.min(1, 0.4f + 0.6f * (Math.max(0, one) + Math.max(0, two)));
	}

	/** Once per picture of the world. x, y, z: what the corners are seen from. partial: how much of the next tick has passed. */
	public void draw(double x, double y, double z, float partial, Painter out) {
		if (here.isEmpty() || !enabled()) return;
		double[] eye = Game.I.camera();
		look(eye);
		for (Follower f : here.values()) f.draw(x, y, z, eye, partial, out);
	}

	/** Game.view at the camera. And how far a block can get from the sides of the picture. */
	private static double[][] view;
	private static double wide, high;

	private static void look(double[] eye) {
		view = Game.I.view(eye);
		double[] a = view[0], b = view[1], c = view[2];
		if (a[3] * a[3] + b[3] * b[3] + c[3] * c[3] > 1e-4) { // 1.7.10 gives the eyes of the player, so look for the place where all three are 0
			double x = b[1] * c[2] - b[2] * c[1], y = b[2] * c[0] - b[0] * c[2], z = b[0] * c[1] - b[1] * c[0], all = a[0] * x + a[1] * y + a[2] * z;
			eye[0] -= (a[3] * x + b[3] * (a[2] * c[1] - a[1] * c[2]) + c[3] * (a[1] * b[2] - a[2] * b[1])) / all;
			eye[1] -= (a[3] * y + b[3] * (a[0] * c[2] - a[2] * c[0]) + c[3] * (a[2] * b[0] - a[0] * b[2])) / all;
			eye[2] -= (a[3] * z + b[3] * (a[1] * c[0] - a[0] * c[1]) + c[3] * (a[0] * b[1] - a[1] * b[0])) / all;
		}
		wide = Math.sqrt(1 + a[0] * a[0] + a[1] * a[1] + a[2] * a[2]);
		high = Math.sqrt(1 + b[0] * b[0] + b[1] * b[1] + b[2] * b[2]);
	}

	/** Whether something so big can be in the picture. x, y, z: its middle, seen from the camera. */
	private static boolean visible(double x, double y, double z, double round) {
		double ahead = view[2][0] * x + view[2][1] * y + view[2][2] * z;
		return ahead > -round && Math.abs(view[0][0] * x + view[0][1] * y + view[0][2] * z) < ahead + round * wide && Math.abs(view[1][0] * x + view[1][1] * y + view[1][2] * z) < ahead + round * high;
	}

	private static final class Follower {
		/** To the right and ahead of the player: where it stands first, and where else if there is a wall. */
		private static final double[][][] SPOTS = {{{1.25, -0.35}, {-1.25, -0.35}, {0, -1.3}, {0, 0}}, {{0, -1.5}, {1.1, -0.6}, {-1.1, -0.6}, {0, 0}}, {{0.9, 1.3}, {-0.9, 1.3}, {1.25, -0.35}, {0, 0}}};
		/** It stays where it is until the player is so far away, and then comes until it is at its spot. */
		private static final double LEASH = 2.7, CLOSE = 0.5, LOST = 12;

		final PetArt art;
		final PetArt.Pose pose = new PetArt.Pose();
		final float[] corners;
		boolean seen, going, fresh = true;
		int age, spot;
		double x, y, z, yaw, head, step, walk, air, hop, speed;
		double lastX, lastY, lastZ, lastYaw, lastHead, lastStep, lastWalk, lastAir;

		Follower(PetArt art) {
			this.art = art;
			this.corners = new float[art.size()];
		}

		void tick(double[] body, int place) {
			lastX = x;
			lastY = y;
			lastZ = z;
			lastYaw = yaw;
			lastHead = head;
			lastStep = step;
			lastWalk = walk;
			lastAir = air;
			age++;
			double look = body[3], away = Math.hypot(body[0] - x, body[2] - z);
			boolean jump = fresh || away > LOST || Math.abs(body[1] - y) > LOST;
			if (away > LEASH || away < CLOSE || jump) going = true;
			double dx = 0, dz = 0;
			if (going) {
				double rx = -Math.cos(Math.toRadians(look)), rz = -Math.sin(Math.toRadians(look));
				double[][] spots = SPOTS[place];
				if (age % 20 == 0) spot = 0;
				for (int i = 0; i < spots.length; i++) {
					double[] s = spots[(spot + i) % spots.length];
					dx = body[0] + rx * s[0] + rz * s[1] - x;
					dz = body[2] + rz * s[0] - rx * s[1] - z;
					if (!Double.isNaN(Game.I.floor(x + dx, body[1], z + dz))) {
						spot = (spot + i) % spots.length;
						break;
					}
				}
			}
			double left = Math.hypot(dx, dz);
			if (jump) {
				x += dx;
				z += dz;
				speed = 0;
			} else {
				if (left < 0.15) going = false;
				speed += (Math.min(1.4, left * 0.28) - speed) * 0.6;
				if (speed < 0.01) speed = 0;
				double go = Math.min(speed, left);
				if (left > 0) {
					x += dx / left * go;
					z += dz / left * go;
				}
			}
			// high above the ground, for example on an elytra, and inside a wall it stays level with the player
			double floor = Game.I.floor(x, body[1], z);
			double to = Double.isNaN(floor) || floor < body[1] - 4 ? body[1] : floor, up = to + (art.fly ? 0.7 : 0) - y;
			y += jump ? up : up > 0 ? Math.min(up, Math.max(0.1, up * 0.4)) : Math.max(up, Math.min(-0.12, up * 0.35));

			double turn = wrap((speed > 0.05 && left > 0.1 ? Math.toDegrees(Math.atan2(-dx, dz)) : look) - yaw);
			if (jump) yaw = look;
			else if (speed > 0.05 || Math.abs(turn) > 40) yaw += Math.max(-28, Math.min(28, turn * 0.35));
			head += (Math.max(-45, Math.min(45, wrap(look - yaw))) * (speed > 0.05 ? 0.3 : 1) - head) * 0.3;
			walk += (Math.min(1, speed * 7) - walk) * 0.4;
			step += Math.min(1.3, speed * 7);
			if (walk > 0.15) hop += 0.42;
			else hop = Math.abs(Math.sin(hop)) < 0.25 ? 0 : hop + 0.42; // it finishes the last hop
			air = Math.abs(Math.sin(hop));
			if (jump) {
				lastX = x;
				lastY = y;
				lastZ = z;
				lastYaw = yaw;
				fresh = false;
			}
		}

		void draw(double camX, double camY, double camZ, double[] eye, float t, Painter out) {
			double ax = lastX + (x - lastX) * t, ay = lastY + (y - lastY) * t, az = lastZ + (z - lastZ) * t;
			double ex = ax - eye[0], ey = ay + 0.3 - eye[1], ez = az - eye[2], far = ex * ex + ey * ey + ez * ez;
			if (far < 0.5 || far > FAR * FAR * 2) return; // not inside the camera
			if (!visible(ex, ay + art.middle() - eye[1], ez, art.round() + 0.1)) return;
			pose.t = (age + t) / 20.0;
			pose.walk = lastWalk + (walk - lastWalk) * t;
			pose.step = lastStep + (step - lastStep) * t;
			pose.air = lastAir + (air - lastAir) * t;
			pose.yaw = -Math.toRadians(lastHead + (head - lastHead) * t);
			int end = art.corners(corners, pose, ax - camX, ay - camY, az - camZ, lastYaw + (yaw - lastYaw) * t, eye[0] - camX, eye[1] - camY, eye[2] - camZ);
			out.pet(art.texture(), corners, pose.glow, end, ax, ay, az);
		}

		private static double wrap(double d) {
			d %= 360;
			return d >= 180 ? d - 360 : d < -180 ? d + 360 : d;
		}
	}
}
