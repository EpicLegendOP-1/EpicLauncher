package com.epicstudios.epiclauncher.client;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * Everything the mods ask of Minecraft. One implementation per family of versions, so the mods
 * themselves are written once.
 */
public abstract class Game {
	public static Game I;

	public static final class Effect {
		public Object icon;
		public String name;
		public int ticks;
		public boolean infinite;
	}

	/** The block or entity the player looks at, or the animal they ride. */
	public static final class Target {
		public Object item;
		public String name = "", detail = "";
		public float health = -1, maxHealth;
		public double speed, jump;
		public boolean player;
	}

	/** Something in the world that gets a label. */
	public static final class Spot {
		public double x, y, z;
		public String text;
		public int color;
	}

	// ---- keys and pages ----

	public abstract Key key(String id, String title, int defaultKey);

	/** Values for defaultKey; letters are their upper-case character. */
	public static final int NONE = 0, RSHIFT = 1, F7 = 2, F8 = 3, F9 = 4, LALT = 5;

	public abstract Key forward();

	public abstract Key back();

	public abstract Key left();

	public abstract Key right();

	public abstract Key jump();

	public abstract Key sneak();

	public abstract Key sprint();

	public abstract Key attack();

	public abstract Key use();

	/** Opens a Page or one of Minecraft's own screens; null returns to the game. */
	public abstract void show(Object screen);

	/** The open Page or Minecraft screen, or null while playing. */
	public abstract Object screen();

	public abstract Key.Press mouse(int button);

	// ---- the game ----

	public abstract String version();

	public abstract String config();

	public abstract void warn(String text, Throwable e);

	public abstract boolean inWorld();

	public abstract boolean hudHidden();

	public abstract boolean chatOpen();

	public abstract boolean windowActive();

	public abstract int fps();

	public abstract int ping();

	public abstract int players();

	/** The player's ID on this server, or null. */
	public abstract UUID playerId();

	/** The IDs of everyone on this server that the game knows of. */
	public abstract Collection<UUID> playerIds();

	/** The ID of the player with exactly this name, or null. */
	public abstract UUID playerNamed(String name);

	public abstract boolean singleplayer();

	/** The server's address, or null. */
	public abstract String server();

	/** The port of the player's own world if it is open to LAN, otherwise 0. */
	public abstract int lanPort();

	/** Opens the player's own world to LAN with the game mode it has; guests can't use commands. Returns the port, or 0. */
	public abstract int openLan();

	/** Leaves the world the player is in and goes to this address. It counts as a LAN world, which also takes local accounts. */
	public abstract void join(String address, String friend);

	/** Leaves the world the player is in and goes to this server, like from Minecraft's own server list. */
	public abstract void joinServer(String address, String name);

	/** Leaves the server and shows why, like when a server disconnects the player. */
	public abstract void leave(String why);

	/**
	 * Gives a player in the own world operator, or takes it away. Only for someone whose account Mojang confirmed when they
	 * joined: Minecraft gives everyone else an ID made from their name. False when they aren't here.
	 */
	public abstract boolean operator(UUID player, boolean on);

	/** Where a player stands: x, y of the feet and z. Null when they aren't near, are invisible, or the game is paused. */
	public abstract double[] body(UUID player);

	/**
	 * How high the ground is at this place, for somebody whose feet are at y: the top of the highest block up to a bit more than one
	 * block above and 5 below. NaN inside a wall, and -1000 when there is nothing.
	 */
	public abstract double floor(double x, double y, double z);

	/** One glowing speck, for the sparks of emotes. Must not be called while the game is paused. */
	public abstract void dust(double x, double y, double z, int rgb, float size);

	/** The switches for the parts of a player's skin (cape, jacket, sleeves...) as a number with 8 bits, or -1 when they aren't near. */
	public abstract int parts(UUID player);

	/** Tells the server other switches than the ones in the settings; -1 tells the real ones again. */
	public abstract void parts(int bits);

	/** Tells worlds and servers apart for waypoints. */
	public abstract String world();

	public abstract String pack();

	public abstract String graphicsCard();

	// ---- the player ----

	public abstract String playerName();

	public abstract double x();

	public abstract double y();

	public abstract double z();

	/** Movement during the last tick. */
	public abstract double dx();

	public abstract double dy();

	public abstract double dz();

	public abstract float yaw();

	public abstract float pitch();

	/** Direction of the camera, which can differ from the player's. */
	public abstract float cameraYaw();

	public abstract float health();

	public abstract float maxHealth();

	public abstract float absorption();

	public abstract int food();

	public abstract float saturation();

	public abstract int armor();

	public abstract int level();

	public abstract float levelProgress();

	public abstract int air();

	public abstract int maxAir();

	public abstract boolean onGround();

	public abstract boolean sprinting();

	public abstract boolean sneaking();

	public abstract boolean flying();

	public abstract boolean gliding();

	/** 0 to 1: how charged the next hit is. Always 1 before Minecraft 1.9. */
	public abstract float attackStrength();

	/** How long the held item has been in use, in ticks. */
	public abstract int using();

	// ---- items ----

	/** Main inventory: 0 to 8 is the hotbar, 9 to 35 the rest. Never null. */
	public abstract Object slot(int i);

	/** 0 helmet to 3 boots. */
	public abstract Object armorItem(int i);

	public abstract Object hand();

	public abstract Object offhand();

	public abstract boolean empty(Object item);

	public abstract int count(Object item);

	/** 0 for items that don't wear out. */
	public abstract int maxDamage(Object item);

	public abstract int damage(Object item);

	public abstract String name(Object item);

	/** Like "diamond_sword". */
	public abstract String id(Object item);

	public abstract Object item(String id);

	/** 0 to 1 while the item can't be used again yet. */
	public abstract float cooldown(Object item);

	public abstract List<Effect> effects();

	// ---- the world ----

	/** Like "overworld", "the_nether" and "the_end". */
	public abstract String dimension();

	public abstract String biome();

	public abstract int light(boolean sky);

	public abstract long dayTime();

	public abstract boolean raining();

	public abstract boolean thundering();

	public abstract int entities();

	/** The world's spawn point as {x, z}, or null. */
	public abstract double[] spawn();

	public abstract Target block();

	public abstract Target entity();

	/** Cheaper than entity(), for every frame. */
	public abstract boolean aimingAtMob();

	public abstract Target mount();

	/** 0 to 100, or -1 while no block is being broken. */
	public abstract int breaking();

	/** Lit TNT nearby with the seconds left. */
	public abstract List<Spot> tnt();

	public abstract List<Spot> droppedItems(double within);

	/** Camera position. */
	public abstract double[] camera();

	/**
	 * Where a point of the world is for the camera: {x, y, ahead}. Divided by "ahead", x goes from -1 (left) to 1 (right) and
	 * y from -1 (bottom) to 1 (top). "ahead" is the distance in blocks in the direction of the view, below 0 behind the camera.
	 */
	public abstract double[] aim(double x, double y, double z);

	/**
	 * The same for everything drawn in this picture, without asking the game for each point: what one block along x, y and z adds
	 * to each number of aim(), and then the number itself at this place.
	 */
	public double[][] view(double[] at) {
		double[] from = aim(at[0], at[1], at[2]);
		double[][] view = new double[3][4];
		for (int i = 0; i < 3; i++) {
			double[] to = aim(at[0] + (i == 0 ? 1 : 0), at[1] + (i == 1 ? 1 : 0), at[2] + (i == 2 ? 1 : 0));
			for (int k = 0; k < 3; k++) view[k][i] = to[k] - from[k];
			view[i][3] = from[i];
		}
		return view;
	}

	/** Where a point of the world is on a screen of this size, or null when it is out of view. */
	public final float[] project(double x, double y, double z, int width, int height) {
		double[] a = aim(x, y, z);
		if (a[2] <= 0.1 || Math.abs(a[0]) > 1.1 * a[2] || Math.abs(a[1]) > 1.1 * a[2]) return null;
		return new float[] {(float) ((a[0] / a[2] + 1) / 2 * width), (float) ((1 - a[1] / a[2]) / 2 * height)};
	}

	// ---- doing things ----

	public abstract void actionBar(String text);

	/** A message only this player sees. */
	public abstract void tell(String text);

	/** The same with words to click behind it. Each one is {word, command that is sent, hint}. Old versions only break the hint where it has a line break. */
	public abstract void tell(String text, String[]... links);

	/** Sends chat or, with a slash, a command. */
	public abstract void say(String text);

	/** "click", "ping", "hit" or "alert". */
	public abstract void sound(String name);

	/** A sound of Minecraft at a place in the world. It has three names: since 1.13, in 1.9 to 1.12, and before. */
	public abstract void sound(String since113, String since19, String before, float volume, float pitch, double x, double y, double z);

	/**
	 * How Minecraft holds a sword in the right hand: where the grip is, seen from the shoulder in sixteenths of a block, and how
	 * far down the blade points, of 1.
	 */
	public double[] swordHold() { return new double[] {-1, 8.5, -0.3, 0.1736}; }

	/**
	 * Where Minecraft draws the nether star in the right hand, seen from the arm: its middle in sixteenths of a block, the
	 * way its flat side faces, the way its top points, and how big it is in blocks.
	 */
	public double[] starHold() { return new double[] {-1, 9, -5, 0, -1, 0, 0, 0, -1, 0.55}; }

	public abstract void copy(String text);

	public abstract void clearChat();

	public abstract void clearToasts();

	/** 0 first person, 1 behind, 2 in front. */
	public abstract int perspective();

	public abstract void perspective(int p);

	public abstract void hitboxes(boolean on);

	public abstract void chunkBorders(boolean on);

	public abstract void smoothCamera(boolean on);

	public abstract void lowEndSettings();

	/** Draws the HUD; a slow version may repeat the last picture instead. */
	public void drawHud(Runnable draw) { draw.run(); }

	/**
	 * Options the mods switch: "clouds", "shadows", "distance", "blur". "fps" is the FPS limit, 0 without one; "vsync"
	 * is 0 or 1. "vulkan" is 1 while Vulkan draws; setting it to 0 picks OpenGL for the next start. "textures" is 1
	 * while far textures are smoothed (only to read).
	 */
	public abstract int option(String name);

	public abstract void option(String name, int value);

	public abstract void saveOptions();

	/** True when the chunks around the player are there. */
	public abstract boolean ground();

	/** Recolors the enchantment glint when needed; versions that get the color while drawing have nothing to do. */
	public void glint(com.epicstudios.epiclauncher.client.mods.EnchantGlint m) {}

	/** Makes a texture for the mods (colors as ARGB), and gives it back. Only between or before the draws of a frame. */
	public abstract Object texture(String name, int w, int h, int[] argb);

	public abstract void free(Object texture);

	/** False for mods this Minecraft version has no use for. */
	public abstract boolean supports(String mod);
}
