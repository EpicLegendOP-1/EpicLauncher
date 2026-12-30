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

/** Drives Minecraft 1.7.10 from a command file, for automated checks; see DevTest of the newer versions. */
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
					if (mc != null && mc.currentScreen != null | mc.world != null && Files.isRegularFile(Paths.get(DIR, "cmd"))) mc.method_6635(() -> poll(mc)).get();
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

	private String run(MinecraftClient mc, String[] a) throws Exception {
		switch (a[0]) {
			case "emote": Modules.EMOTES.play(com.epicstudios.epiclauncher.client.mods.Emotes.ALL[Integer.parseInt(a[1])]); break;
			case "emotes": Game.I.show(new com.epicstudios.epiclauncher.client.ui.EmotePage()); break;
			case "aura": { // aura <cape>: two seconds of it around the player at once
				try {
					java.lang.reflect.Method m = com.epicstudios.epiclauncher.client.mods.Aura.class.getDeclaredMethod("tick", double.class, double.class, double.class, int.class);
					m.setAccessible(true);
					double[] at = Game.I.body(Game.I.playerId());
					for (com.epicstudios.epiclauncher.client.mods.CapeArt c : com.epicstudios.epiclauncher.client.mods.EpicCapes.ALL) if (c.id.equals(a[1])) for (int i = 0; i < 40; i++) m.invoke(c.aura, at[0], at[1], at[2], i);
				} catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
				break;
			}
			case "menu": Game.I.show(new EpicMenu(null, a.length > 1 ? Modules.find(a[1]) : null)); break;
			case "friends": Game.I.show(new com.epicstudios.epiclauncher.client.ui.FriendsPage(null)); break;
			case "kick": Game.I.show(new com.epicstudios.epiclauncher.client.ui.KickPage(null)); break;
			case "invite": return String.valueOf(com.epicstudios.epiclauncher.client.Friends.invite(a[1])); // invite <friend code>: opens the world
			case "ask": com.epicstudios.epiclauncher.client.Friends.ask(a[1], "to", a[2]); break; // ask join|kick|accept... <friend code>
			case "hudedit": Game.I.show(new HudEditor(null)); break;
			case "rewinds": Game.I.show(new RewindListPage(null)); break;
			case "close": mc.setScreen(null); break;
			case "inv": mc.setScreen(new net.minecraft.client.gui.screen.ingame.SurvivalInventoryScreen(mc.field_3805)); break;
			case "pause": mc.setScreen(new net.minecraft.client.gui.screen.GameMenuScreen()); break;
			case "on": for (Module m : Modules.ALL) if (a[1].equals("all") || m.id.equals(a[1])) m.setEnabled(true); break;
			case "off": for (Module m : Modules.ALL) if (a[1].equals("all") && !m.id.equals("rewind") || m.id.equals(a[1])) m.setEnabled(false); break;
			case "chat": mc.field_3805.method_1262("/" + String.join(" ", java.util.Arrays.copyOfRange(a, 1, a.length))); break;
			case "key": // key <title with _ for spaces> click|down|up
				for (KeyBinding k : mc.options.allKeys) {
					if (!k.getTranslationKey().equals(a[1].replace('_', ' '))) continue;
					if (a[2].equals("click")) KeyBinding.onKeyPressed(k.getCode());
					else KeyBinding.setKeyPressed(k.getCode(), a[2].equals("down"));
				}
				break;
			case "f5": com.epicstudios.epiclauncher.client.Game.I.perspective(Integer.parseInt(a[1])); break; // 0: own eyes, 1: from behind, 2: from the front
			case "look": mc.field_3805.yaw = Float.parseFloat(a[1]); mc.field_3805.pitch = Float.parseFloat(a[2]); break;
			case "state": return "level=" + (mc.world != null) + " screen=" + Game.I.screen() + " fps=" + Game.I.fps() + (mc.field_3805 == null ? "" : " pos=" + mc.field_3805.x + "," + mc.field_3805.y + "," + mc.field_3805.z);
			case "newworld":
				mc.startIntegratedServer("test" + System.currentTimeMillis(), "Test", info(a.length > 1 ? LevelGeneratorType.FLAT : LevelGeneratorType.DEFAULT));
				break;
			case "lan": // lan: lets a second test game join, prints the port
				mc.getServer().setOnlineMode(false);
				for (java.lang.reflect.Method m : mc.getServer().getClass().getMethods()) if (m.getReturnType() == String.class && m.getParameterCount() == 2 && m.getParameterTypes()[0].isEnum() && m.getParameterTypes()[1] == boolean.class) return String.valueOf(m.invoke(mc.getServer(), creative(m.getParameterTypes()[0]), true));
				return "no way to open it";
			case "join": // join <port>
				mc.setScreen(new net.minecraft.client.gui.screen.ConnectScreen(new TitleScreen(), mc, new net.minecraft.client.network.ServerInfo("Test server", "127.0.0.1:" + a[1], false)));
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
			case "quit": mc.scheduleStop(); break;
			default: return "unknown";
		}
		return "ok";
	}
}
