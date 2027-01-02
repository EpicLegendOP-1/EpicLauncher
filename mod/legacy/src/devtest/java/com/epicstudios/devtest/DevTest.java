package com.epicstudios.devtest;

import com.epicstudios.epiclauncher.client.Game;
import com.epicstudios.epiclauncher.client.Module;
import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.client.rewind.EditorPage;
import com.epicstudios.epiclauncher.client.rewind.Recording;
import com.epicstudios.epiclauncher.client.rewind.RewindListPage;
import com.epicstudios.epiclauncher.client.ui.EpicMenu;
import com.epicstudios.epiclauncher.client.ui.HudEditor;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.List;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.world.level.LevelGeneratorType;
import net.minecraft.world.level.LevelInfo;

/** Drives Minecraft 1.8.9 from a command file, for automated checks; see DevTest of the newer versions. */
public class DevTest implements ClientModInitializer {
	private static final String DIR = System.getenv("EPIC_TEST_DIR");

	@Override
	public void onInitializeClient() {
		if (DIR == null) return;
		// EPIC_AUDIT=1 loads every class the mod changes, so all broken hooks show up in one run
		if (System.getenv("EPIC_AUDIT") != null) org.spongepowered.asm.mixin.MixinEnvironment.getCurrentEnvironment().audit();
		Thread t = new Thread(() -> {
			while (true) {
				try {
					Thread.sleep(50);
					MinecraftClient mc = MinecraftClient.getInstance();
					if (mc != null && mc.currentScreen != null | mc.world != null && Files.isRegularFile(Paths.get(DIR, "cmd"))) mc.submit(() -> poll(mc)).get();
				} catch (Exception e) {
					e.printStackTrace();
				}
			}
		}, "Epic test driver");
		t.setDaemon(true);
		t.start();
	}

	private void poll(MinecraftClient mc) {
		Path f = Paths.get(DIR, "cmd");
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
				Files.write(Paths.get(DIR, "out"), (l + " => " + r + "\n").getBytes(StandardCharsets.UTF_8), StandardOpenOption.CREATE, StandardOpenOption.APPEND);
			}
		} catch (java.io.IOException e) {
			e.printStackTrace();
		}
	}

	/** The game mode's class has another name in 1.12, so it is looked up. */
	private static Object creative(Class<?> modes) { return modes.getEnumConstants()[2]; }

	private static LevelInfo info(LevelGeneratorType type) throws Exception {
		for (java.lang.reflect.Constructor<?> c : LevelInfo.class.getConstructors())
			if (c.getParameterCount() == 5) return ((LevelInfo) c.newInstance(7L, creative(c.getParameterTypes()[1]), true, false, type)).enableCommands();
		throw new IllegalStateException();
	}

	private static java.lang.reflect.Field field(Class<?> c, String name) throws Exception {
		java.lang.reflect.Field f = c.getDeclaredField(name);
		f.setAccessible(true);
		return f;
	}

	private static volatile float spin;
	private static Thread spinner;

	/** Turns the player all the time, like someone looking around. */
	private static void spin(MinecraftClient mc, float degreesPerSecond) {
		spin = degreesPerSecond;
		if (spinner != null) return;
		spinner = new Thread(() -> {
			long last = System.nanoTime();
			while (true) {
				try { Thread.sleep(1); } catch (InterruptedException e) { return; }
				long now = System.nanoTime();
				if (spin != 0 && mc.player != null) mc.player.prevYaw = mc.player.yaw += spin * (now - last) / 1e9f;
				last = now;
			}
		}, "Epic test spinner");
		spinner.setDaemon(true);
		spinner.start();
	}

	private String run(MinecraftClient mc, String[] a) throws Exception {
		switch (a[0]) {
			case "petcost": { // petcost <times>: how many pets are drawn, where the camera is for them, and microseconds for one picture
				final int[] seen = new int[2];
				double[] eye = Game.I.camera();
				int n = Integer.parseInt(a[1]);
				long t = 0;
				for (int k = 0; k < 2; k++) { // the first round warms up
					seen[0] = 0;
					t = System.nanoTime();
					for (int i = 0; i < n; i++) Modules.PETS.draw(eye[0], eye[1], eye[2], i % 10 / 10f, new com.epicstudios.epiclauncher.client.mods.Pets.Painter() {
						@Override public void pet(Object x, float[] v, int glow, int end, double px, double py, double pz) { seen[0]++; seen[1] = end / 32; }
					});
				}
				return "pets drawn " + seen[0] / n + ", sides of the last " + seen[1] + ", picture " + (System.nanoTime() - t) / 1000.0 / n + " us";
			}
			case "pet": Modules.PETS.take(com.epicstudios.epiclauncher.client.mods.PetArt.find(a[1])); break; // pet <id|none>
			case "emote": Modules.EMOTES.play(com.epicstudios.epiclauncher.client.mods.Emotes.ALL[Integer.parseInt(a[1])]); break;
			case "emotes": Game.I.show(new com.epicstudios.epiclauncher.client.ui.EmotePage()); break;
			case "menu": Game.I.show(new EpicMenu(null, a.length > 1 ? Modules.find(a[1]) : null)); break;
			case "friends": Game.I.show(new com.epicstudios.epiclauncher.client.ui.FriendsPage(null)); break;
			case "kick": Game.I.show(new com.epicstudios.epiclauncher.client.ui.KickPage(null)); break;
			case "invite": return String.valueOf(com.epicstudios.epiclauncher.client.Friends.invite(a[1])); // invite <friend code>: opens the world
			case "ask": com.epicstudios.epiclauncher.client.Friends.ask(a[1], "to", a[2]); break; // ask join|kick|accept... <friend code>
			case "hudedit": Game.I.show(new HudEditor(null)); break;
			case "rewinds": Game.I.show(new RewindListPage(null)); break;
			case "close": mc.setScreen(null); break;
			case "inv": mc.setScreen(new net.minecraft.client.gui.screen.ingame.SurvivalInventoryScreen(mc.player)); break;
			case "pause": mc.setScreen(new net.minecraft.client.gui.screen.GameMenuScreen()); break;
			case "on": for (Module m : Modules.ALL) if (a[1].equals("all") || m.id.equals(a[1])) m.setEnabled(true); break;
			case "off": for (Module m : Modules.ALL) if (a[1].equals("all") && !m.id.equals("rewind") || m.id.equals(a[1])) m.setEnabled(false); break;
			case "chat": mc.player.sendChatMessage("/" + String.join(" ", java.util.Arrays.copyOfRange(a, 1, a.length))); break;
			case "server": { // like chat, but may contain colour codes
				String line = String.join(" ", java.util.Arrays.copyOfRange(a, 1, a.length));
				mc.getServer().submit(() -> { mc.getServer().getCommandManager().execute(mc.getServer().getPlayerManager().getPlayers().get(0), line); });
				break;
			}
			case "key": // key <title with _ for spaces> click|down|up
				for (KeyBinding k : mc.options.allKeys) {
					if (!k.getTranslationKey().equals(a[1].replace('_', ' '))) continue;
					if (a[2].equals("click")) KeyBinding.onKeyPressed(k.getCode());
					else KeyBinding.setKeyPressed(k.getCode(), a[2].equals("down"));
				}
				break;
			case "f5": com.epicstudios.epiclauncher.client.Game.I.perspective(Integer.parseInt(a[1])); break; // 0: own eyes, 1: from behind, 2: from the front
			case "look": mc.player.prevYaw = mc.player.yaw = Float.parseFloat(a[1]); mc.player.prevPitch = mc.player.pitch = Float.parseFloat(a[2]); break;
			case "state": return "level=" + (mc.world != null) + " screen=" + Game.I.screen() + " fps=" + MinecraftClient.getCurrentFps() + (mc.player == null ? "" : " pos=" + mc.player.getPos());
			case "newworld":
				mc.startIntegratedServer("test" + System.currentTimeMillis(), "Test", info(a.length > 1 ? LevelGeneratorType.FLAT : LevelGeneratorType.DEFAULT));
				break;
			case "world": mc.startIntegratedServer(a[1], "Test", null); break; // world <folder>: opens a saved world
			case "lan": // lan: lets a second test game join, prints the port
				mc.getServer().setOnlineMode(false);
				for (java.lang.reflect.Method m : mc.getServer().getClass().getMethods()) if (m.getReturnType() == String.class && m.getParameterCount() == 2 && m.getParameterTypes()[0].isEnum() && m.getParameterTypes()[1] == boolean.class) return String.valueOf(m.invoke(mc.getServer(), creative(m.getParameterTypes()[0]), true));
				return "no way to open it";
			case "join": // join <port>
				mc.setScreen(new net.minecraft.client.gui.screen.ConnectScreen(new TitleScreen(), mc, new net.minecraft.client.network.ServerInfo("Test server", "127.0.0.1:" + a[1], false)));
				break;
			case "drop": // closes the connection without waiting: this runs under the game's task lock, "disconnect" can hang there
				for (java.lang.reflect.Field f : net.minecraft.network.ClientConnection.class.getDeclaredFields()) if (f.getType() == io.netty.channel.Channel.class) {
					f.setAccessible(true);
					((io.netty.channel.Channel) f.get(mc.getNetworkHandler().getClientConnection())).close();
				}
				break;
			case "disconnect":
				mc.world.disconnect();
				mc.connect(null);
				mc.setScreen(new TitleScreen());
				break;
			case "edit": { // edit <index> [clip]
				Recording r = Recording.list().get(Integer.parseInt(a[1]));
				EditorPage.open(new TitleScreen(), r, a.length > 2 ? r.meta.clips.get(Integer.parseInt(a[2])) : null);
				break;
			}
			case "ed": { // ed <method> [number]: runs an action of the open page by name
				Object e = Game.I.screen();
				for (java.lang.reflect.Method m : e.getClass().getDeclaredMethods()) if (m.getName().equals(a[1]) && m.getParameterCount() == a.length - 2) {
					m.setAccessible(true);
					if (a.length == 2) m.invoke(e);
					else m.invoke(e, m.getParameterTypes()[0] == int.class ? (Object) Integer.parseInt(a[2]) : (Object) Double.parseDouble(a[2]));
				}
				break;
			}
			case "set": { // set <field.path> <value> on the open page
				Object o = Game.I.screen();
				String[] path = a[1].split("\\.");
				for (int i = 0; ; i++) {
					java.lang.reflect.Field f = null;
					for (Class<?> c = o.getClass(); f == null && c != null; c = c.getSuperclass()) for (java.lang.reflect.Field x : c.getDeclaredFields()) if (x.getName().equals(path[i])) f = x;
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
				break;
			}
			case "option": Game.I.option(a[1], Integer.parseInt(a[2])); break;
			case "mod": { // mod <id> [setting value]: changes a setting, or resets the mod
				Module m = Modules.find(a[1]); if (a.length == 2) m.reset();
				else for (com.epicstudios.epiclauncher.client.Setting<?> s : m.settings) if (s.id.equals(a[2])) s.load(new com.google.gson.JsonPrimitive(String.join(" ", java.util.Arrays.copyOfRange(a, 3, a.length))));
				break; }
			case "visible": { // the chunk sections in view, in order, as one number: must not depend on FPS Boost
				java.lang.reflect.Field f = mc.worldRenderer.getClass().getDeclaredField("visibleChunks");
				f.setAccessible(true);
				List<?> all = (List<?>) f.get(mc.worldRenderer);
				int hash = 0;
				for (Object o : all) {
					java.lang.reflect.Field c = o.getClass().getDeclaredField("chunk");
					c.setAccessible(true);
					hash = hash * 31 + ((net.minecraft.client.world.BuiltChunk) c.get(o)).getPos().hashCode();
				}
				return all.size() + " sections, " + hash;
			}
			case "search": { // search own|game: looks for the visible sections again in the next frame, with our search or Minecraft's
				Object w = mc.worldRenderer;
				if (a[1].equals("game")) {
					field(Class.forName("com.epicstudios.epiclauncher.legacy.Sight"), "maker").set(null, null);
					field(w.getClass(), "epic$sight").set(w, null);
					field(w.getClass(), "visibleChunks").set(w, new java.util.ArrayList<Object>());
				}
				field(w.getClass(), "needsTerrainUpdate").setBoolean(w, true);
				break;
			}
			case "reload": mc.reloadResources(); break;
			case "fly": mc.player.abilities.flying = true; break;
			case "spin": spin(mc, Float.parseFloat(a[1])); break; // spin <degrees per second>, 0 stops
			case "players": { // players <n> [enchanted] [blocks away]: other players around, standing in rows in front
				int away = a.length > 3 ? Integer.parseInt(a[3]) : 4;
				for (int i = 0; i < Integer.parseInt(a[1]); i++) {
					net.minecraft.entity.player.OtherClientPlayerEntity p = new net.minecraft.entity.player.OtherClientPlayerEntity(mc.world, new com.mojang.authlib.GameProfile(new java.util.UUID(1, i), "Player" + i));
					p.refreshPositionAndAngles(mc.player.x - 5 + i % 10, mc.player.y, mc.player.z + away + i / 10 * 2, 180, 0);
					p.headYaw = p.prevHeadYaw = 180;
					for (int s = 0; s < 4; s++) p.inventory.setInvStack(36 + s, new net.minecraft.item.ItemStack(net.minecraft.item.Item.byRawId(313 - s)));
					p.inventory.setInvStack(0, new net.minecraft.item.ItemStack(net.minecraft.item.Item.byRawId(276)));
					if (a.length > 2) for (int s = 0; s < 40; s++) if (p.inventory.getInvStack(s) != null) {
						net.minecraft.nbt.NbtCompound one = new net.minecraft.nbt.NbtCompound(), all = new net.minecraft.nbt.NbtCompound();
						net.minecraft.nbt.NbtList list = new net.minecraft.nbt.NbtList();
						one.putShort("id", (short) 34);
						one.putShort("lvl", (short) 3);
						list.add(one);
						all.put("ench", list);
						p.inventory.getInvStack(s).setNbt(all);
					}
					mc.world.addEntity(-1000 - i, p);
				}
				break;
			}
			case "packs": return com.epicstudios.epiclauncher.client.rewind.Rewind.I.packs().toString();
			case "boom": mc.world.loadedEntities.add(null); break; // a crash of the game itself, in its next tick
			case "quit": mc.scheduleStop(); break;
			default: return "unknown";
		}
		return "ok";
	}
}
