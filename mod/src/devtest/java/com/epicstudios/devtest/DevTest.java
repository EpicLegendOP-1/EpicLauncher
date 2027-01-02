package com.epicstudios.devtest;

import com.epicstudios.epiclauncher.client.Game;
import com.epicstudios.epiclauncher.client.Module;
import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.client.rewind.RewindListPage;
import com.epicstudios.epiclauncher.client.ui.EpicMenu;
import com.epicstudios.epiclauncher.client.ui.HudEditor;
import com.epicstudios.epiclauncher.platform.Platform;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.Minecraft;

/**
 * Drives the client from a command file, for automated checks. Only on the classpath of
 * "gradlew runClient", never in the built mod. Set EPIC_TEST_DIR and write lines to its "cmd" file.
 */
public class DevTest implements ClientModInitializer {
	private static final String DIR = System.getenv("EPIC_TEST_DIR");

	@Override
	public void onInitializeClient() {
		if (DIR == null) return;
		// EPIC_AUDIT=1 loads every class the mod changes, so all broken hooks show up in one run
		if (System.getenv("EPIC_AUDIT") != null) org.spongepowered.asm.mixin.MixinEnvironment.getCurrentEnvironment().audit();
		if (System.getenv("EPIC_FPS_LOG") != null) logFps();
		// between frames instead of on ticks, because a paused replay has no ticks
		Thread t = new Thread(() -> {
			Minecraft mc = Minecraft.getInstance();
			while (true) {
				try {
					Thread.sleep(50);
					if (Files.isRegularFile(Path.of(DIR, "cmd"))) mc.submit(() -> poll(mc)).join();
				} catch (InterruptedException e) {
					return;
				}
			}
		}, "Epic test driver");
		t.setDaemon(true);
		t.start();
	}

	/** EPIC_FPS_LOG=seconds: writes "seconds since start, FPS, processor ms per frame, compiled methods' ms, slowest()" to the file "fps". */
	private static void logFps() {
		int every = Integer.parseInt(System.getenv("EPIC_FPS_LOG"));
		Thread t = new Thread(() -> {
			var threads = java.lang.management.ManagementFactory.getThreadMXBean();
			var jit = java.lang.management.ManagementFactory.getCompilationMXBean();
			long start = System.nanoTime(), render = 0, cpu = 0, frames = 0, last = start, compiled = 0;
			while (true) {
				try {
					Thread.sleep(every * 1000L);
					if (render == 0) for (Thread x : Thread.getAllStackTraces().keySet()) if (x.getName().equals("Render thread")) render = x.threadId();
					long now = System.nanoTime(), c = threads.getThreadCpuTime(render), f = FRAMES.get(), j = jit.getTotalCompilationTime();
					long n = Math.max(1, f - frames);
					Files.writeString(Path.of(DIR, "fps"), String.format(java.util.Locale.ROOT, "%d %.0f %.3f %d %s%n", (now - start) / 1000000000L, n * 1e9 / (now - last), (c - cpu) / 1e6 / n, j - compiled, slowest()),
						java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND);
					cpu = c; frames = f; last = now; compiled = j;
				} catch (InterruptedException | java.io.IOException e) {
					return;
				}
			}
		}, "Epic FPS log");
		t.setDaemon(true);
		t.start();
		try { // Minecraft 26.1 and newer; older versions have no such event, so nothing is counted there
			Class<?> events = Class.forName("net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents"), end = Class.forName(events.getName() + "$EndMain");
			@SuppressWarnings("unchecked")
			var event = (net.fabricmc.fabric.api.event.Event<Object>) events.getField("END_MAIN").get(null);
			event.register(java.lang.reflect.Proxy.newProxyInstance(end.getClassLoader(), new Class<?>[] {end}, (proxy, method, args) -> {
				FRAMES.incrementAndGet();
				frame();
				if (GPU_MS > 0) java.util.concurrent.locks.LockSupport.parkNanos((long) (GPU_MS * 1e6));
				return null;
			}));
		} catch (ReflectiveOperationException e) {
			System.out.println("No FPS log in this version: " + e);
		}
	}

	private static final java.util.concurrent.ConcurrentLinkedQueue<Long> TIMES = new java.util.concurrent.ConcurrentLinkedQueue<>();
	private static long lastFrame;

	private static void frame() {
		long now = System.nanoTime();
		if (lastFrame != 0) TIMES.add(now - lastFrame);
		lastFrame = now;
	}

	/** Of the frames since the last call: FPS of the slowest hundredth, the longest one in ms, and how many took over 50 ms. */
	private static String slowest() {
		long[] t = new long[TIMES.size()];
		for (int i = 0; i < t.length; i++) t[i] = TIMES.poll();
		if (t.length < 2) return "0 0 0";
		java.util.Arrays.sort(t);
		long sum = 0;
		int n = Math.max(1, t.length / 100);
		for (int i = t.length - n; i < t.length; i++) sum += t[i];
		return String.format(java.util.Locale.ROOT, "%.0f %.1f %d", n * 1e9 / sum, t[t.length - 1] / 1e6, java.util.Arrays.stream(t).filter(x -> x > 50_000_000L).count());
	}

	/** EPIC_GPU_MS: waits this long in every frame, like for a slow graphics card. */
	private static final double GPU_MS = System.getenv("EPIC_GPU_MS") == null ? 0 : Double.parseDouble(System.getenv("EPIC_GPU_MS"));
	private static final java.util.concurrent.atomic.AtomicLong FRAMES = new java.util.concurrent.atomic.AtomicLong();

	private void poll(Minecraft mc) {
		Path f = Path.of(DIR, "cmd");
		try {
			List<String> lines = Files.readAllLines(f);
			Files.delete(f);
			for (String l : lines) {
				String r;
				try {
					r = run(mc, l.trim().split(" "));
				} catch (Throwable t) {
					t.printStackTrace();
					r = "ERROR " + t;
				}
				Files.writeString(Path.of(DIR, "out"), l + " => " + r + "\n", java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND);
			}
		} catch (java.io.IOException e) {
			e.printStackTrace();
		}
	}

	/** The switches for an emote; for the first five the others stay as they were. */
	private static int bits(int n) { return n < 6 ? 0x80 | 0x78 | n : 0x80 | 6 | n - 6 << 3; }

	private String run(Minecraft mc, String[] a) throws Exception {
		switch (a[0]) {
			case "menu" -> Game.I.show(new EpicMenu(null, a.length > 1 ? Modules.find(a[1]) : null)); // menu [id]: with the page of this mod
			case "capes" -> { // capes <n> <cape|mixed|none>: so many players around you who wear this cape (only on this side)
				var capes = new java.util.HashMap<java.util.UUID, String>();
				var all = com.epicstudios.epiclauncher.client.mods.EpicCapes.ALL;
				for (int i = 0; i < Integer.parseInt(a[1]); i++) {
					var id = new java.util.UUID(0x4000L, i);
					if (!a[2].equals("none")) capes.put(id, a[2].equals("mixed") ? all[i % all.length].id : a[2]);
					if (mc.level.getEntity(9000 + i) != null) continue;
					var p = new net.minecraft.client.player.RemotePlayer(mc.level, new com.mojang.authlib.GameProfile(id, "Crowd" + i));
					p.setId(9000 + i);
					p.setUUID(id);
					p.setPos(mc.player.getX() - 7 + i % 8 * 2, mc.player.getY(), mc.player.getZ() + 4 + i / 8 * 2);
					for (Class<?> c = p.getClass(); c != null; c = c.getSuperclass()) for (var part : c.getDeclaredFields()) if (part.getName().equals("DATA_PLAYER_MODE_CUSTOMISATION")) { // shows the cape
						part.setAccessible(true);
						@SuppressWarnings("unchecked") var parts = (net.minecraft.network.syncher.EntityDataAccessor<Byte>) part.get(null);
						p.getEntityData().set(parts, (byte) 127);
					}
					mc.level.addEntity(p);
				}
				var f = com.epicstudios.epiclauncher.client.mods.EpicLogo.class.getDeclaredField("capes");
				f.setAccessible(true);
				f.set(Modules.LOGO, capes);
			}
			case "pet" -> Modules.PETS.take(com.epicstudios.epiclauncher.client.mods.PetArt.find(a[1])); // pet <id|none>: the player's own
			case "petsof" -> { // petsof <n>: every player from "capes" gets another pet (only on this side)
				var pets = new java.util.HashMap<java.util.UUID, String>();
				var all = com.epicstudios.epiclauncher.client.mods.PetArt.ALL;
				for (int i = 0; i < Integer.parseInt(a[1]); i++) pets.put(new java.util.UUID(0x4000L, i), all[i % all.length].id);
				var f = com.epicstudios.epiclauncher.client.mods.EpicLogo.class.getDeclaredField("pets");
				f.setAccessible(true);
				f.set(Modules.LOGO, pets);
			}
			case "emote" -> Modules.EMOTES.play(com.epicstudios.epiclauncher.client.mods.Emotes.ALL[Integer.parseInt(a[1])]); // emote <index>: the player's own
			case "cost" -> { // cost: milliseconds of the game thread for particles and emotes
				var out = new StringBuilder();
				for (int round = 0; round < 3; round++) {
					long t = System.nanoTime();
					t = System.nanoTime();
					for (int k = 0; k < 10; k++) mc.particleEngine.tick();
					out.append(String.format("particles/tick %.3f; ", (System.nanoTime() - t) / 1e6 / 10));
					for (int k = 0; k < 20; k++) mc.particleEngine.tick();
					t = System.nanoTime();
					for (int k = 0; k < 2000; k++) com.epicstudios.epiclauncher.client.mods.Emotes.ALL[k % 15].pose(k / 20f);
					out.append(String.format("pose %.5f; ", (System.nanoTime() - t) / 1e6 / 2000));
					t = System.nanoTime();
					for (int k = 0; k < 200; k++) Modules.EMOTES.tick();
					out.append(String.format("emotes tick %.4f; ", (System.nanoTime() - t) / 1e6 / 200));
				}
				var c = com.epicstudios.epiclauncher.client.mods.EpicCapes.ALL[12];
				var paint = c.getClass().getDeclaredMethod("paint", int.class); paint.setAccessible(true);
				for (int round = 0; round < 3; round++) {
					long t = System.nanoTime();
					for (int k = 0; k < 10; k++) paint.invoke(c, k);
					out.append(String.format("cape picture %.3f; ", (System.nanoTime() - t) / 1e6 / 10));
				}
				long t = System.nanoTime();
				for (int k = 0; k < 10; k++) Game.I.texture("cape/test/" + k, 64, 32, new int[2048]);
				return out.append(String.format("upload %.3f", (System.nanoTime() - t) / 1e6 / 10)).toString();
			}
			case "emotes" -> Game.I.show(new com.epicstudios.epiclauncher.client.ui.EmotePage());
			case "emotesign" -> { // emotesign <number|mixed>: the players from "capes" start an emote, told by their skin parts like a server would
				var users = new java.util.HashSet<java.util.UUID>();
				for (int i = 0; mc.level.getEntity(9000 + i) instanceof net.minecraft.client.player.RemotePlayer p; i++) {
					users.add(p.getUUID());
					p.getEntityData().set(com.epicstudios.epiclauncher.client.mixin.PartsAccessor.epic$parts(), (byte) (a[1].equals("rest") ? 127 : bits(a[1].equals("mixed") ? i % 15 + 1 : Integer.parseInt(a[1]))));
				}
				var u = Modules.LOGO.getClass().getDeclaredField("users");
				u.setAccessible(true);
				u.set(Modules.LOGO, users);
			}
			case "parts" -> { // the skin parts that the server has for the player, which others get too
				var sp = mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID());
				return String.valueOf(sp.getEntityData().get(com.epicstudios.epiclauncher.client.mixin.PartsAccessor.epic$parts()) & 255);
			}
			case "lan" -> { return "port " + Game.I.openLan(); } // like Open to LAN
			case "friends" -> Game.I.show(new com.epicstudios.epiclauncher.client.ui.FriendsPage(null));
			case "kick" -> Game.I.show(new com.epicstudios.epiclauncher.client.ui.KickPage(null));
			case "invite" -> { return String.valueOf(com.epicstudios.epiclauncher.client.Friends.invite(a[1])); } // invite <friend code>: opens the world
			case "ask" -> com.epicstudios.epiclauncher.client.Friends.ask(a[1], "to", a[2]); // ask join|kick|accept... <friend code>
			case "isop" -> { // isop <name>, in the own world
				var p = mc.getSingleplayerServer().getPlayerList().getPlayerByName(a[1]);
				return p == null ? "not here" : p.getUUID() + " of " + mc.getSingleplayerServer().getPlayerList().getMaxPlayers();
			}
			case "hudedit" -> Game.I.show(new HudEditor(null));
			case "rewinds" -> Game.I.show(new RewindListPage(null));
			case "inv" -> Platform.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
			case "pause" -> Platform.setScreen(new net.minecraft.client.gui.screens.PauseScreen(true));
			case "close" -> Platform.setScreen(null);
			case "on" -> { for (Module m : Modules.ALL) if (a[1].equals("all") || m.id.equals(a[1])) m.setEnabled(true); }
			case "off" -> { for (Module m : Modules.ALL) if (a[1].equals("all") && !m.id.equals("rewind") || m.id.equals(a[1])) m.setEnabled(false); }
			case "defaults" -> { for (Module m : Modules.ALL) { m.reset(); if (m.enabled()) m.onEnable(); } }
			case "chat" -> mc.getConnection().sendCommand(String.join(" ", java.util.Arrays.copyOfRange(a, 1, a.length)));
			case "key" -> {
				for (var k : mc.options.keyMappings) if (k.getName().equals(a[1])) { if (a[2].equals("click")) net.minecraft.client.KeyMapping.click(com.mojang.blaze3d.platform.InputConstants.getKey(k.saveString())); else k.setDown(a[2].equals("down")); }
			}
			case "f5" -> Game.I.perspective(Integer.parseInt(a[1])); // 0: own eyes, 1: from behind, 2: from the front
			case "look" -> { mc.player.setYRot(Float.parseFloat(a[1])); mc.player.setXRot(Float.parseFloat(a[2])); }
			case "state" -> { return "level=" + (mc.level != null) + " screen=" + Game.I.screen() + " fps=" + mc.getFps() + (mc.player == null ? "" : " pos=" + mc.player.position()); }
			case "call" -> { return String.valueOf(Class.forName(a[1]).getMethod(a[2]).invoke(null)); }
			case "connect" -> net.minecraft.client.gui.screens.ConnectScreen.startConnecting(new net.minecraft.client.gui.screens.TitleScreen(), mc,
				net.minecraft.client.multiplayer.resolver.ServerAddress.parseString(a[1]),
				new net.minecraft.client.multiplayer.ServerData("test", a[1], net.minecraft.client.multiplayer.ServerData.Type.OTHER), false, null);
			case "respawn" -> { mc.player.respawn(); Platform.setScreen(null); }
			case "newworld" -> {
				Class<?> c = net.minecraft.client.gui.screens.worldselection.CreateWorldScreen.class;
				for (var m : c.getMethods()) if (m.getName().equals("testWorld")) { m.invoke(null, mc, (Runnable) () -> {}); return "ok"; }
				c.getMethod("openFresh", Minecraft.class, net.minecraft.client.gui.screens.Screen.class).invoke(null, mc, null);
			}
			case "cheats" -> { // allows commands on the create world screen
				if (Platform.screen() instanceof net.minecraft.client.gui.screens.worldselection.CreateWorldScreen c) { var f = c.getClass().getDeclaredField("uiState"); f.setAccessible(true); ((net.minecraft.client.gui.screens.worldselection.WorldCreationUiState) f.get(c)).setAllowCommands(true); }
			}
			case "normal" -> { // normal <seed>: the usual world type with this seed, on the create world screen
				var c = Platform.screen(); var f = c.getClass().getDeclaredField("uiState"); f.setAccessible(true);
				var ui = (net.minecraft.client.gui.screens.worldselection.WorldCreationUiState) f.get(c);
				for (var t : ui.getNormalPresetList()) if (t.preset() != null && t.preset().is(net.minecraft.world.level.levelgen.presets.WorldPresets.NORMAL)) ui.setWorldType(t);
				ui.setSeed(a[1]);
			}
			case "flat" -> { // the superflat world type, on the create world screen
				var c = Platform.screen(); var f = c.getClass().getDeclaredField("uiState"); f.setAccessible(true);
				var ui = (net.minecraft.client.gui.screens.worldselection.WorldCreationUiState) f.get(c);
				for (var t : ui.getNormalPresetList()) if (t.preset() != null && t.preset().is(net.minecraft.world.level.levelgen.presets.WorldPresets.FLAT)) ui.setWorldType(t);
				ui.setSeed("1");
			}
			case "create" -> { var m = Platform.screen().getClass().getDeclaredMethod("onCreate"); m.setAccessible(true); m.invoke(Platform.screen()); }
			case "yes" -> { // answers yes on a confirm screen
				if (Platform.screen() instanceof net.minecraft.client.gui.screens.ConfirmScreen c) for (var f : net.minecraft.client.gui.screens.ConfirmScreen.class.getDeclaredFields())
					if (f.getType() == it.unimi.dsi.fastutil.booleans.BooleanConsumer.class) { f.setAccessible(true); ((it.unimi.dsi.fastutil.booleans.BooleanConsumer) f.get(c)).accept(true); return "ok"; }
			}
			case "disconnect" -> com.epicstudios.epiclauncher.platform.Api.quitWorld();
			case "edit" -> { // edit <index> [clip]: opens a recording in the editor
				var r = com.epicstudios.epiclauncher.client.rewind.Recording.list().get(Integer.parseInt(a[1]));
				com.epicstudios.epiclauncher.client.rewind.EditorPage.open(new net.minecraft.client.gui.screens.TitleScreen(), r, a.length > 2 ? r.meta.clips.get(Integer.parseInt(a[2])) : null);
			}
			case "ed" -> { // ed <method> [number]: runs an editor action by name
				Object e = Game.I.screen();
				for (var m : e.getClass().getDeclaredMethods()) if (m.getName().equals(a[1]) && m.getParameterCount() == a.length - 2) {
					m.setAccessible(true);
					if (a.length == 2) m.invoke(e);
					else m.invoke(e, m.getParameterTypes()[0] == int.class ? (Object) Integer.parseInt(a[2]) : (Object) Double.parseDouble(a[2]));
				}
			}
			case "set" -> { // set <field.path> <value> on the current screen
				Object o = Game.I.screen();
				String[] path = a[1].split("\\.");
				for (int i = 0; ; i++) {
					java.lang.reflect.Field f = null;
					for (Class<?> c = o.getClass(); f == null && c != null; c = c.getSuperclass()) for (var x : c.getDeclaredFields()) if (x.getName().equals(path[i])) f = x;
					f.setAccessible(true);
					if (i < path.length - 1) { o = f.get(o); continue; }
					if (f.getType() == int.class) f.setInt(o, Integer.parseInt(a[2]));
					else if (f.getType() == boolean.class) f.setBoolean(o, a[2].equals("true"));
					else if (f.getType() == String.class) f.set(o, a.length > 2 ? String.join(" ", java.util.Arrays.copyOfRange(a, 2, a.length)) : "");
					else if (f.getType() == float.class) f.setFloat(o, Float.parseFloat(a[2]));
					else if (f.getType() == double.class) f.setDouble(o, Double.parseDouble(a[2]));
					else f.set(o, a[2]);
					break;
				}
			}
			case "mod" -> { // mod <id> [setting value]: changes a setting, or resets the mod
				Module m = Modules.find(a[1]); if (a.length == 2) m.reset();
				else for (com.epicstudios.epiclauncher.client.Setting<?> s : m.settings) if (s.id.equals(a[2])) s.load(new com.google.gson.JsonPrimitive(String.join(" ", java.util.Arrays.copyOfRange(a, 3, a.length)))); }
			case "shield" -> { // another player: "is blocking" arrives before the shield, then the shield is damaged
				var p = new net.minecraft.client.player.RemotePlayer(mc.level, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "Other"));
				p.setPos(mc.player.getX(), mc.player.getY(), mc.player.getZ() + 3);
				var f = net.minecraft.world.entity.LivingEntity.class.getDeclaredField("DATA_LIVING_ENTITY_FLAGS");
				f.setAccessible(true);
				p.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STICK));
				p.getEntityData().set((net.minecraft.network.syncher.EntityDataAccessor<Byte>) f.get(null), (byte) 3);
				p.tick();
				p.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.SHIELD));
				StringBuilder s = new StringBuilder();
				for (int i = 0; i < 3; i++) { p.tick(); s.append(p.isUsingItem()).append(' ').append(p.getUseItem()).append(' ').append(p.getUseItemRemainingTicks()).append("; "); }
				p.getEntityData().set((net.minecraft.network.syncher.EntityDataAccessor<Byte>) f.get(null), (byte) 0);
				p.tick();
				return s + "down: " + p.getUseItem() + " " + p.getUseItemRemainingTicks();
			}
			case "packs" -> { return com.epicstudios.epiclauncher.client.rewind.Rewind.I.packs() + " loading=" + com.epicstudios.epiclauncher.client.rewind.Rewind.I.loading() + " shaders=" + com.epicstudios.epiclauncher.client.rewind.ShaderPacks.inUse(); }
			case "boom" -> { // a crash of the game itself, in its next tick
				boolean[] once = {true};
				net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(c -> { if (once[0]) { once[0] = false; throw new IllegalStateException("boom"); } });
			}
			case "shot" -> { // shot <file> [width height]: the finished picture, also at another size than the window's
				if (a.length > 2) com.epicstudios.epiclauncher.platform.RewindPlatform.renderSize(Integer.parseInt(a[2]), Integer.parseInt(a[3]));
				com.epicstudios.epiclauncher.platform.RewindPlatform.renderFrame(com.epicstudios.epiclauncher.platform.Api.timer(), null);
				picture(com.epicstudios.epiclauncher.platform.RewindPlatform.target(), i -> { try (i) { i.writeToFile(Path.of(DIR, a[1])); } catch (java.io.IOException e) { e.printStackTrace(); } });
			}
			case "small" -> { // small <file>: the world as the FPS Upscaler drew it for the last picture, before enlarging
				var f = Class.forName("com.epicstudios.epiclauncher.platform.Upscale").getDeclaredField("small"); f.setAccessible(true);
				picture((com.mojang.blaze3d.pipeline.RenderTarget) f.get(null), i -> { try (i) { i.writeToFile(Path.of(DIR, a[1])); } catch (java.io.IOException e) { e.printStackTrace(); } });
			}
			case "faster" -> { // what the FPS Upscaler does right now
				return Modules.UPSCALER.status().replace("\n", " | ");
			}
			case "petcost" -> { // petcost <times>: microseconds of the game thread for one picture and one step of all pets, without handing the corners to the game
				var pets = Modules.PETS; var eye = Game.I.camera(); int n = Integer.parseInt(a[1]); long[] r = new long[2]; int[] seen = new int[2];
				var threads = (com.sun.management.ThreadMXBean) java.lang.management.ManagementFactory.getThreadMXBean();
				long mem = 0;
				for (int k = 0; k < 2; k++) { // the first round warms up
					seen[0] = 0; mem = threads.getThreadAllocatedBytes(Thread.currentThread().getId()); long t = System.nanoTime();
					for (int i = 0; i < n; i++) pets.draw(eye[0], eye[1], eye[2], i % 10 / 10f, (x, v, g, end, px, py, pz) -> { seen[0]++; seen[1] = end / 32; });
					r[0] = System.nanoTime() - t; mem = threads.getThreadAllocatedBytes(Thread.currentThread().getId()) - mem; t = System.nanoTime();
					for (int i = 0; i < n; i++) pets.clock();
					r[1] = System.nanoTime() - t;
				}
				return "pets drawn " + seen[0] / n + ", sides of the last " + seen[1] + ", picture " + r[0] / 1000.0 / n + " us, step " + r[1] / 1000.0 / n + " us, bytes per picture " + mem / n;
			}
			case "time" -> { // time <frames>: milliseconds for each frame, waiting for the graphics card
				long t = System.nanoTime();
				for (int i = 0; i < Integer.parseInt(a[1]); i++) { com.epicstudios.epiclauncher.platform.RewindPlatform.renderFrame(com.epicstudios.epiclauncher.platform.Api.timer(), null); org.lwjgl.opengl.GL11.glFinish(); }
				return (System.nanoTime() - t) / 1e6 / Integer.parseInt(a[1]) + " ms";
			}
			case "option" -> Game.I.option(a[1], Integer.parseInt(a[2])); // option <name> <number>: see Game.option
			case "crowd" -> { // crowd <number>: that many players in the player list, every third with the Epic Logo
				var add = net.minecraft.client.multiplayer.ClientPacketListener.class;
				var users = new java.util.HashSet<java.util.UUID>();
				for (int i = 0; i < Integer.parseInt(a[1]); i++) {
					var id = java.util.UUID.randomUUID();
					var info = new net.minecraft.client.multiplayer.PlayerInfo(new com.mojang.authlib.GameProfile(id, "Crowd" + i), false);
					for (String n : new String[] {"playerInfoMap", "listedPlayers"}) {
						var f = add.getDeclaredField(n);
						f.setAccessible(true);
						Object o = f.get(mc.getConnection());
						if (o instanceof java.util.Map) ((java.util.Map<Object, Object>) o).put(id, info); else ((java.util.Collection<Object>) o).add(info);
					}
					if (i % 3 == 0) users.add(id);
				}
				var u = Modules.LOGO.getClass().getDeclaredField("users");
				u.setAccessible(true);
				u.set(Modules.LOGO, users);
				if (a.length > 2) { // crowd <number> ranks: they all have a rank with a glint, also in their name
					var of = com.epicstudios.epiclauncher.client.mods.Rank.class.getDeclaredMethod("of", com.google.gson.JsonObject.class);
					of.setAccessible(true);
					Object rank = of.invoke(null, com.google.gson.JsonParser.parseString("{\"name\":\"Owner\",\"color\":\"#8B5CF6\",\"glint\":\"#FFFFFF\",\"top\":true}"));
					var ranks = new java.util.HashMap<java.util.UUID, Object>();
					String[] each = {"{\"name\":\"Elite\",\"color\":\"#FFB52E\",\"order\":3}", "{\"name\":\"Owner\",\"color\":\"#8B5CF6\",\"glint\":\"#FFFFFF\",\"top\":true,\"order\":0}",
						"{\"name\":\"Epyc\",\"color\":\"#A3FF12\",\"glint\":\"#F4FFD6\",\"order\":2}", "{\"name\":\"Mod\",\"color\":\"#34D399\",\"glint\":\"#D4FFE6\",\"order\":1}"};
					int at = 0;
					for (var id : users) ranks.put(id, a[2].equals("each") ? of.invoke(null, com.google.gson.JsonParser.parseString(each[at++ % 4])) : rank); // crowd <number> each: one of every rank, mixed
					var r = Modules.LOGO.getClass().getDeclaredField("ranks");
					r.setAccessible(true);
					r.set(Modules.LOGO, ranks);
				}
			}
			case "quit" -> mc.stop();
			default -> { return "unknown"; }
		}
		return "ok";
	}

	/** Minecraft 1.21.1 gives the picture back, newer versions hand it over later. */
	private static void picture(com.mojang.blaze3d.pipeline.RenderTarget t, java.util.function.Consumer<com.mojang.blaze3d.platform.NativeImage> to) throws ReflectiveOperationException {
		for (var m : net.minecraft.client.Screenshot.class.getMethods()) if (m.getName().equals("takeScreenshot")) {
			if (m.getParameterCount() == 1) { to.accept((com.mojang.blaze3d.platform.NativeImage) m.invoke(null, t)); return; }
			if (m.getParameterCount() == 2 && m.getParameterTypes()[1] == java.util.function.Consumer.class) { m.invoke(null, t, to); return; }
		}
	}

	private static Module find(String id) {
		return Modules.ALL.stream().filter(m -> m.id.equals(id)).findFirst().orElseThrow();
	}
}
