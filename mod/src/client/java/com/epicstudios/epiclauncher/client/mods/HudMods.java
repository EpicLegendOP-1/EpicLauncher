package com.epicstudios.epiclauncher.client.mods;

import com.epicstudios.epiclauncher.Gfx;
import com.epicstudios.epiclauncher.Theme;
import com.epicstudios.epiclauncher.client.HudModule;
import com.epicstudios.epiclauncher.client.Module;
import com.epicstudios.epiclauncher.client.Setting;
import com.epicstudios.epiclauncher.client.Stats;
import com.epicstudios.epiclauncher.client.Style;
import com.epicstudios.epiclauncher.client.TextHud;
import com.epicstudios.epiclauncher.platform.Platform;
import com.mojang.blaze3d.platform.InputConstants;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** Every mod that draws a box on the HUD. */
public final class HudMods {
	private static final PotionEffects EFFECTS = new PotionEffects();

	private HudMods() {}

	/** True while our effect list replaces Minecraft's own icons. */
	public static boolean hidesVanillaEffects() {
		return EFFECTS.enabled() && EFFECTS.hideVanilla.on();
	}

	public static void addAll(List<Module> out) {
		out.add(new Fps());
		out.add(new Ping());
		out.add(new Cps());
		out.add(new Keystrokes());
		out.add(new Coordinates());
		out.add(new Direction());
		out.add(new ArmorStatus());
		out.add(EFFECTS);
		out.add(new Clock());
		out.add(new Playtime());
		out.add(new Memory());
		out.add(new Speed());
		out.add(new Combo());
		out.add(new Reach());
		out.add(new ItemCounter());
		out.add(new HeldItem());
		out.add(new ServerAddress());
		out.add(new DayCounter());
		out.add(new PackDisplay());
		out.add(new Saturation());
		out.add(new Stopwatch());
		out.add(new Tps());
		out.add(new BlockInfo());
		out.add(new PlayerCount());
		out.add(new LightLevel());
		out.add(new AttackCooldown());
	}

	static String time(long ms) {
		long s = ms / 1000;
		return s >= 3600 ? String.format("%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60) : String.format("%d:%02d", s / 60, s % 60);
	}

	static String title(String path) {
		StringBuilder b = new StringBuilder();
		for (String p : path.split("_")) {
			if (p.isEmpty()) continue;
			if (b.length() > 0) b.append(' ');
			b.append(Character.toUpperCase(p.charAt(0))).append(p.substring(1));
		}
		return b.toString();
	}

	static final class Fps extends TextHud {
		Fps() { super("fps", "FPS", "Shows your frames per second.", Items.CLOCK, true, "~FPS", 0, 0, 4, 4); }

		@Override protected String value() { return String.valueOf(mc.getFps()); }
	}

	static final class Ping extends TextHud {
		Ping() { super("ping", "Ping", "Shows your delay to the server.", Items.ENDER_PEARL, true, "~ms", 0, 0, 58, 4); }

		@Override protected String value() {
			if (mc.isLocalServer() || mc.getConnection() == null || mc.player == null) return "0";
			PlayerInfo i = mc.getConnection().getPlayerInfo(mc.player.getUUID());
			return i == null ? "-" : String.valueOf(i.getLatency());
		}

		@Override protected String sampleValue() { return "24"; }
	}

	static final class Cps extends TextHud {
		private final Setting.Bool right = bool("right", "Show right clicks", true);

		Cps() { super("cps", "CPS", "Counts your clicks per second.", Items.STONE_BUTTON, true, "~CPS", 0, 0, 4, 22); }

		@Override protected int everyTicks() { return 1; }

		@Override protected String value() { return right.on() ? Stats.cps(false) + " | " + Stats.cps(true) : String.valueOf(Stats.cps(false)); }
	}

	static final class Keystrokes extends HudModule {
		private final Setting.Bool mouse = bool("mouse", "Show mouse buttons", true);
		private final Setting.Bool cps = bool("cps", "CPS on mouse buttons", true);
		private final Setting.Bool space = bool("space", "Show space bar", true);
		private final Setting.Color pressed = color("pressed", "Pressed colour", 0xCC8B5CF6);
		private final float[] glow = new float[7];
		private long last;

		Keystrokes() { super("keystrokes", "Keystrokes", "Shows WASD, mouse and space as you press them.", Items.LEVER, false, 0, 0, 4, 60); }

		private void key(Gfx g, int i, KeyMapping k, String label, int x, int y, int kw, int kh, float step) {
			glow[i] = Math.max(0, Math.min(1, glow[i] + (k.isDown() ? step : -step)));
			g.round(x, y, x + kw, y + kh, background.on() ? Theme.mix(Style.hudBackground(), pressed.get(), glow[i]) : Theme.alpha(pressed.get(), Math.round((pressed.get() >>> 24) * glow[i])));
			g.text(label, x + (kw - g.textWidth(label)) / 2 + 1, y + (kh - 8) / 2 + 1, color(), shadow.on());
		}

		private static String name(KeyMapping k) {
			String s = k.getTranslatedKeyMessage().getString();
			return s.length() > 3 ? s.substring(0, 1) : s.toUpperCase(Locale.ROOT);
		}

		@Override protected void draw(Gfx g, boolean sample) {
			long now = System.nanoTime();
			float step = Math.min(1, (now - last) / 90_000_000f);
			last = now;
			var o = mc.options;
			key(g, 0, o.keyUp, name(o.keyUp), 21, 0, 19, 19, step);
			key(g, 1, o.keyLeft, name(o.keyLeft), 0, 21, 19, 19, step);
			key(g, 2, o.keyDown, name(o.keyDown), 21, 21, 19, 19, step);
			key(g, 3, o.keyRight, name(o.keyRight), 42, 21, 19, 19, step);
			int y = 42;
			if (mouse.on()) {
				key(g, 4, o.keyAttack, cps.on() ? Stats.cps(false) + " L" : "LMB", 0, y, 29, 17, step);
				key(g, 5, o.keyUse, cps.on() ? Stats.cps(true) + " R" : "RMB", 31, y, 30, 17, step);
				y += 19;
			}
			if (space.on()) {
				key(g, 6, o.keyJump, "\u2014", 0, y, 61, 11, step);
				y += 13;
			}
			w = 61;
			h = y - 2;
		}
	}

	static final class Coordinates extends HudModule {
		private final Setting.Bool biome = bool("biome", "Show biome", true);
		private final Setting.Bool nether = bool("nether", "Nether / Overworld coordinates", true);
		private final Setting.Bool decimals = bool("decimals", "Decimals", false);
		private final List<String> lines = new ArrayList<>();
		private int width, wait;

		Coordinates() { super("coordinates", "Coordinates", "Your position, biome and matching Nether position.", Items.FILLED_MAP, true, 0, 0, 4, 40); }

		@Override public void tick() {
			if (--wait > 0 || mc.player == null) return;
			wait = 2;
			build();
		}

		private void build() {
			lines.clear();
			width = 0;
			if (mc.player == null || mc.level == null) {
				lines.add("XYZ: 128 / 64 / -256");
				lines.add("Plains");
				return;
			}
			double x = mc.player.getX(), y = mc.player.getY(), z = mc.player.getZ();
			lines.add(decimals.on() ? String.format(Locale.ROOT, "XYZ: %.1f / %.1f / %.1f", x, y, z)
				: "XYZ: " + (int) Math.floor(x) + " / " + (int) Math.floor(y) + " / " + (int) Math.floor(z));
			String dim = mc.level.dimension().identifier().getPath();
			if (nether.on() && dim.equals("the_nether")) lines.add("Overworld: " + (int) Math.floor(x * 8) + " / " + (int) Math.floor(z * 8));
			else if (nether.on() && dim.equals("overworld")) lines.add("Nether: " + (int) Math.floor(x / 8) + " / " + (int) Math.floor(z / 8));
			if (biome.on()) mc.level.getBiome(mc.player.blockPosition()).unwrapKey().ifPresent(k -> lines.add(title(k.identifier().getPath())));
		}

		@Override protected void draw(Gfx g, boolean sample) {
			if (sample) build();
			if (width == 0) for (String s : lines) width = Math.max(width, g.textWidth(s));
			box(g, width + 10, lines.size() * 10 + 5);
			for (int i = 0; i < lines.size(); i++) g.text(lines.get(i), 5, 4 + i * 10, i == 0 ? color() : Theme.MUTED, shadow.on());
		}
	}

	static final class Direction extends HudModule {
		private static final String[] NAMES = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};
		private final Setting.Bool degrees = bool("degrees", "Show degrees", true);

		Direction() { super("direction", "Direction HUD", "A compass bar at the top of the screen.", Items.COMPASS, false, 1, 0, 0, 4); }

		@Override protected void draw(Gfx g, boolean sample) {
			float yaw = mc.player == null ? 180 : Platform.camera().yRot();
			box(g, 160, degrees.on() ? 26 : 16);
			int mid = w / 2;
			for (int i = 0; i < 24; i++) {
				float d = i * 15 - yaw;
				d -= (float) Math.floor((d + 180) / 360) * 360;
				if (Math.abs(d) > 72) continue;
				int px = mid + Math.round(d);
				int a = Math.max(20, 255 - Math.round(Math.abs(d) * 3));
				if (i % 3 == 0) {
					String n = NAMES[i / 3];
					g.text(n, px - g.textWidth(n) / 2, 4, Theme.alpha(i % 6 == 0 ? color() : Theme.MUTED, a), shadow.on());
				} else {
					g.fill(px, 6, px + 1, 10, Theme.alpha(Theme.MUTED, a));
				}
			}
			g.fill(mid, 13, mid + 1, 16, Style.accent());
			if (degrees.on()) g.centeredText(Math.floorMod(Math.round(yaw), 360) + "\u00b0", mid, 16, Style.accent());
		}
	}

	private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

	static final class ArmorStatus extends HudModule {
		private final Setting.Choice layout = choice("layout", "Layout", 0, "Vertical", "Horizontal");
		private final Setting.Choice format = choice("format", "Durability", 0, "Percent", "Left", "Bar only");
		private final Setting.Bool hand = bool("hand", "Show held item", true);
		private List<ItemStack> sampleItems;

		ArmorStatus() { super("armor", "Armor Status", "Your armor with its durability.", Items.DIAMOND_CHESTPLATE, true, 2, 2, -4, -4); }

		private List<ItemStack> items(boolean sample) {
			List<ItemStack> l = new ArrayList<>(5);
			if (mc.player != null) {
				for (EquipmentSlot s : ARMOR) if (!mc.player.getItemBySlot(s).isEmpty()) l.add(mc.player.getItemBySlot(s));
				if (hand.on() && !mc.player.getMainHandItem().isEmpty()) l.add(mc.player.getMainHandItem());
			}
			if (l.isEmpty() && sample) {
				if (sampleItems == null) sampleItems = List.of(new ItemStack(Items.DIAMOND_HELMET), new ItemStack(Items.DIAMOND_CHESTPLATE), new ItemStack(Items.DIAMOND_LEGGINGS), new ItemStack(Items.DIAMOND_BOOTS));
				return sampleItems;
			}
			return l;
		}

		@Override protected void draw(Gfx g, boolean sample) {
			List<ItemStack> items = items(sample);
			if (items.isEmpty()) return;
			boolean text = !format.is(2);
			int cellW = text ? 48 : 20, cellH = 18;
			boolean vert = layout.is(0);
			box(g, vert ? cellW + 2 : cellW * items.size() + 2, vert ? cellH * items.size() + 2 : cellH + 2);
			for (int i = 0; i < items.size(); i++) {
				ItemStack s = items.get(i);
				int x = vert ? 2 : 2 + i * cellW, y = vert ? 2 + i * cellH : 2;
				g.item(s, x, y);
				g.itemBar(s, x, y);
				if (text && s.isDamageableItem()) {
					int left = s.getMaxDamage() - s.getDamageValue();
					float f = left / (float) s.getMaxDamage();
					g.text(format.is(0) ? Math.round(f * 100) + "%" : String.valueOf(left), x + 19, y + 5,
						f > 0.5f ? Theme.mix(Theme.ORANGE, Theme.GREEN, f * 2 - 1) : Theme.mix(Theme.RED, Theme.ORANGE, f * 2), shadow.on());
				}
			}
		}
	}

	static final class PotionEffects extends HudModule {
		private final Setting.Bool names = bool("names", "Show names", true);
		private final Setting.Bool hideVanilla = bool("hide_vanilla", "Hide Minecraft's effect icons", true);

		PotionEffects() { super("effects", "Potion Effects", "Active effects with time left.", Items.POTION, true, 0, 1, 4, 0); }

		@Override protected void draw(Gfx g, boolean sample) {
			Collection<MobEffectInstance> list = mc.player == null ? List.of() : mc.player.getActiveEffects();
			if (list.isEmpty()) {
				if (sample) {
					box(g, 84, 22);
					g.text("Potion effects", 6, 7, color(), shadow.on());
				}
				return;
			}
			int width = 60;
			if (names.on()) for (MobEffectInstance e : list) width = Math.max(width, 28 + g.textWidth(name(e)));
			box(g, width, list.size() * 22 + 2);
			int y = 2;
			for (MobEffectInstance e : list) {
				g.effect(e.getEffect(), 3, y + 1);
				String t = e.isInfiniteDuration() ? "\u221e" : time(e.getDuration() * 50L);
				if (names.on()) {
					g.text(name(e), 24, y + 1, color(), shadow.on());
					g.text(t, 24, y + 11, e.endsWithin(200) ? Theme.RED : Theme.MUTED, shadow.on());
				} else {
					g.text(t, 24, y + 6, e.endsWithin(200) ? Theme.RED : color(), shadow.on());
				}
				y += 22;
			}
		}

		private static String name(MobEffectInstance e) {
			String n = e.getEffect().value().getDisplayName().getString();
			return e.getAmplifier() > 0 ? n + " " + (e.getAmplifier() + 1) : n;
		}
	}

	static final class Clock extends TextHud {
		private static final DateTimeFormatter H24 = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT), H12 = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH);
		private final Setting.Choice format = choice("format", "Format", 0, "24 hour", "12 hour");

		Clock() { super("clock", "Clock", "Real-world time.", Items.CLOCK, false, "", 2, 0, -4, 4); }

		@Override protected int everyTicks() { return 20; }

		@Override protected String value() { return LocalTime.now().format(format.is(0) ? H24 : H12); }
	}

	static final class Playtime extends TextHud {
		Playtime() { super("playtime", "Playtime", "How long you have been in this world or server.", Items.RECOVERY_COMPASS, false, "Played", 2, 0, -4, 22); }

		@Override protected int everyTicks() { return 10; }

		@Override protected String value() { return time(System.currentTimeMillis() - Stats.sessionStart); }
	}

	static final class Memory extends TextHud {
		private final Setting.Choice format = choice("format", "Format", 0, "Percent", "Megabytes");

		Memory() { super("memory", "Memory", "How much of the game's memory is in use.", Items.REDSTONE, false, "Mem", 2, 0, -4, 40); }

		@Override protected int everyTicks() { return 20; }

		@Override protected String value() {
			Runtime r = Runtime.getRuntime();
			long used = r.totalMemory() - r.freeMemory(), max = r.maxMemory();
			return format.is(0) ? used * 100 / max + "%" : (used >> 20) + " / " + (max >> 20) + " MB";
		}
	}

	static final class Speed extends TextHud {
		Speed() { super("speed", "Speedometer", "Your speed in blocks per second.", Items.SUGAR, false, "~b/s", 2, 0, -4, 58); }

		@Override protected int everyTicks() { return 2; }

		@Override protected String value() {
			if (mc.player == null) return "";
			double dx = mc.player.getX() - mc.player.xo, dz = mc.player.getZ() - mc.player.zo;
			return String.format(Locale.ROOT, "%.2f", Math.sqrt(dx * dx + dz * dz) * 20);
		}

		@Override protected String sampleValue() { return "5.61"; }
	}

	static final class Combo extends TextHud {
		private final Setting.Bool hideZero = bool("hideZero", "Hide when there is no combo", false);

		Combo() { super("combo", "Combo Counter", "Hits you landed in a row without being hit.", Items.BLAZE_POWDER, false, "Combo", 1, 1, 0, 30); }

		@Override protected int everyTicks() { return 1; }

		@Override protected String value() {
			if (System.currentTimeMillis() - Stats.lastComboMs > 3000) Stats.combo = 0;
			return Stats.combo == 0 && hideZero.on() ? "" : String.valueOf(Stats.combo);
		}

		@Override protected String sampleValue() { return "3"; }
	}

	static final class Reach extends TextHud {
		Reach() { super("reach", "Reach Display", "Distance of your last hit. It only shows it, it doesn't change your reach.", Items.FISHING_ROD, false, "Reach", 1, 1, 0, 48); }

		@Override protected int everyTicks() { return 1; }

		@Override protected String value() {
			return Stats.lastReach < 0 || System.currentTimeMillis() - Stats.lastReachMs > 3000 ? "-" : String.format(Locale.ROOT, "%.2f", Stats.lastReach);
		}

		@Override protected String sampleValue() { return "2.87"; }
	}

	static final class ItemCounter extends HudModule {
		private final Setting.Bool arrows = bool("arrows", "Arrows", true);
		private final Setting.Bool totems = bool("totems", "Totems", true);
		private final Setting.Bool gapples = bool("gapples", "Golden apples", true);
		private final Setting.Bool pearls = bool("pearls", "Ender pearls", true);
		private final Setting.Bool held = bool("held", "Held item", false);
		private final List<ItemStack> stacks = new ArrayList<>();
		private final List<String> counts = new ArrayList<>();
		private int wait;

		ItemCounter() { super("items", "Item Counter", "Counts arrows, totems, apples and pearls you carry.", Items.CHEST, false, 2, 1, -4, 0); }

		@Override public void tick() {
			if (--wait > 0) return;
			wait = 5;
			stacks.clear();
			counts.clear();
			if (arrows.on()) count(Items.ARROW);
			if (totems.on()) count(Items.TOTEM_OF_UNDYING);
			if (gapples.on()) count(Items.GOLDEN_APPLE);
			if (pearls.on()) count(Items.ENDER_PEARL);
			if (held.on() && !mc.player.getMainHandItem().isEmpty()) count(mc.player.getMainHandItem().getItem());
		}

		private void count(Item it) {
			Inventory inv = mc.player.getInventory();
			int n = 0;
			for (int i = 0; i < inv.getContainerSize(); i++) {
				ItemStack s = inv.getItem(i);
				if (s.is(it)) n += s.getCount();
			}
			if (n == 0) return;
			stacks.add(new ItemStack(it));
			counts.add(String.valueOf(n));
		}

		@Override public boolean hasContent() { return !stacks.isEmpty(); }

		@Override protected void draw(Gfx g, boolean sample) {
			if (stacks.isEmpty()) {
				if (!sample) return;
				stacks.add(new ItemStack(Items.ARROW));
				counts.add("64");
			}
			box(g, 42, stacks.size() * 18 + 2);
			for (int i = 0; i < stacks.size(); i++) {
				g.item(stacks.get(i), 2, 2 + i * 18);
				g.text(counts.get(i), 21, 7 + i * 18, color(), shadow.on());
			}
		}
	}

	static final class HeldItem extends HudModule {
		HeldItem() { super("held", "Held Item", "Name, amount and durability of the item in your hand.", Items.IRON_SWORD, false, 1, 2, 0, -62); }

		@Override protected void draw(Gfx g, boolean sample) {
			ItemStack s = mc.player == null ? ItemStack.EMPTY : mc.player.getMainHandItem();
			if (s.isEmpty()) {
				if (!sample) return;
				s = icon();
			}
			String n = s.getHoverName().getString() + (s.getCount() > 1 ? " x" + s.getCount() : "");
			String d = s.isDamageableItem() ? s.getMaxDamage() - s.getDamageValue() + " / " + s.getMaxDamage() : null;
			int tw = Math.max(g.textWidth(n), d == null ? 0 : g.textWidth(d));
			box(g, tw + 28, 22);
			g.item(s, 3, 3);
			g.text(n, 23, d == null ? 7 : 2, color(), shadow.on());
			if (d != null) g.text(d, 23, 12, Theme.MUTED, shadow.on());
		}
	}

	static final class ServerAddress extends TextHud {
		ServerAddress() { super("server", "Server Address", "Shows the server you are on.", Items.NAME_TAG, false, "", 1, 0, 0, 34); }

		@Override protected int everyTicks() { return 20; }

		@Override protected String value() {
			ServerData d = mc.getCurrentServer();
			return d != null ? d.ip : "Singleplayer";
		}

		@Override protected String sampleValue() { return "play.server.net"; }
	}

	static final class DayCounter extends TextHud {
		DayCounter() { super("day", "Day Counter", "Which in-game day it is.", Items.SUNFLOWER, false, "Day", 2, 0, -4, 76); }

		@Override protected int everyTicks() { return 20; }

		@Override protected String value() { return mc.level == null ? "" : String.valueOf(Platform.dayTime(mc.level) / 24000L); }

		@Override protected String sampleValue() { return "42"; }
	}

	static final class PackDisplay extends TextHud {
		PackDisplay() { super("pack", "Pack Display", "Shows the resource pack you are using.", Items.PAINTING, false, "Pack", 2, 0, -4, 94); }

		@Override protected int everyTicks() { return 40; }

		@Override protected String value() {
			String top = "Default";
			for (Pack p : mc.getResourcePackRepository().getSelectedPacks()) {
				String id = p.getId();
				if (id.startsWith("file/")) top = p.getTitle().getString();
			}
			return top;
		}
	}

	static final class Saturation extends TextHud {
		Saturation() { super("saturation", "Saturation", "Shows your hidden saturation next to hunger.", Items.COOKED_BEEF, false, "Sat", 1, 2, 116, -40); }

		@Override protected String value() { return mc.player == null ? "" : String.format(Locale.ROOT, "%.1f", mc.player.getFoodData().getSaturationLevel()); }

		@Override protected String sampleValue() { return "12.8"; }
	}

	static final class Stopwatch extends TextHud {
		private final KeyMapping toggle = Platform.key("stopwatch", InputConstants.UNKNOWN.getValue());
		private long started, total;

		Stopwatch() {
			super("stopwatch", "Stopwatch", "Start and stop a timer with a key.", Items.REPEATER, false, "", 1, 0, 0, 52);
			keys.add(toggle);
			action("reset", "Set the timer back to zero", "Reset", () -> { started = 0; total = 0; });
		}

		@Override public void tick() {
			while (toggle.consumeClick()) {
				long now = System.currentTimeMillis();
				if (started == 0) started = now;
				else {
					total += now - started;
					started = 0;
				}
			}
			super.tick();
		}

		@Override protected int everyTicks() { return 1; }

		@Override protected String value() {
			long t = total + (started == 0 ? 0 : System.currentTimeMillis() - started);
			return time(t) + "." + t / 100 % 10;
		}
	}

	static final class Tps extends TextHud {
		Tps() { super("tps", "TPS", "How smoothly the server is running (20 is perfect).", Items.COMPARATOR, false, "~TPS", 0, 0, 116, 4); }

		@Override protected int everyTicks() { return 20; }

		@Override protected String value() { return Stats.tps() < 0 ? "-" : String.format(Locale.ROOT, "%.1f", Stats.tps()); }

		@Override protected String sampleValue() { return "20.0"; }
	}

	static final class BlockInfo extends HudModule {
		private BlockState last;
		private ItemStack stack = ItemStack.EMPTY;
		private String name = "", source = "";

		BlockInfo() { super("blockinfo", "Block Info", "Names the block you are looking at.", Items.GRASS_BLOCK, false, 1, 0, 0, 70); }

		@Override public void tick() {
			HitResult r = mc.hitResult;
			if (!(r instanceof BlockHitResult b) || r.getType() != HitResult.Type.BLOCK) {
				last = null;
				return;
			}
			BlockState s = mc.level.getBlockState(b.getBlockPos());
			if (s == last) return;
			last = s;
			stack = new ItemStack(s.getBlock());
			name = s.getBlock().getName().getString();
			source = title(BuiltInRegistries.BLOCK.getKey(s.getBlock()).getNamespace());
		}

		@Override public boolean hasContent() { return last != null; }

		@Override protected void draw(Gfx g, boolean sample) {
			boolean real = last != null;
			String n = real ? name : "Grass Block", src = real ? source : "Minecraft";
			box(g, Math.max(g.textWidth(n), g.textWidth(src)) + 30, 24);
			g.item(real ? stack : icon(), 4, 4);
			g.text(n, 24, 3, color(), shadow.on());
			g.text(src, 24, 13, Style.accent(), shadow.on());
		}
	}

	static final class PlayerCount extends TextHud {
		PlayerCount() { super("players", "Player Count", "How many players are online on the server.", Items.PLAYER_HEAD, false, "Players", 0, 0, 4, 200); }

		@Override protected int everyTicks() { return 20; }

		@Override protected String value() { return mc.getConnection() == null ? "" : String.valueOf(mc.getConnection().getListedOnlinePlayers().size()); }

		@Override protected String sampleValue() { return "120"; }
	}

	static final class LightLevel extends TextHud {
		LightLevel() { super("light", "Light Level", "Light where you stand. Monsters spawn at block light 0.", Items.TORCH, false, "Light", 0, 0, 4, 182); }

		@Override protected String value() {
			if (mc.level == null || mc.player == null) return "";
			BlockPos p = mc.player.blockPosition();
			return mc.level.getBrightness(LightLayer.BLOCK, p) + " block, " + mc.level.getBrightness(LightLayer.SKY, p) + " sky";
		}

		@Override protected String sampleValue() { return "12 block, 15 sky"; }
	}

	static final class AttackCooldown extends HudModule {
		AttackCooldown() { super("cooldown", "Attack Cooldown", "A bar that fills until your next full-strength hit.", Items.GOLDEN_AXE, false, 1, 1, 0, 16); }

		@Override public boolean hasContent() { return mc.player != null && mc.player.getAttackStrengthScale(0) < 1; }

		@Override protected void draw(Gfx g, boolean sample) {
			float f = sample || mc.player == null ? 0.6f : mc.player.getAttackStrengthScale(0);
			box(g, 44, 6);
			g.fill(2, 2, 2 + Math.round(40 * f), 4, Style.accent());
		}
	}
}
