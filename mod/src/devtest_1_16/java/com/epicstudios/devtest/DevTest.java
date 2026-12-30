package com.epicstudios.devtest;

import com.epicstudios.epiclauncher.client.Game;
import com.epicstudios.epiclauncher.client.Module;
import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.client.rewind.RewindListPage;
import com.epicstudios.epiclauncher.client.ui.EpicMenu;
import com.epicstudios.epiclauncher.client.ui.HudEditor;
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

	private static java.util.Map<String, String> names() { return java.util.Map.of("key.epiclauncher.rewind_record", Modules.REWIND.keys.get(0).title(), "key.epiclauncher.menu", "Open Epic Client"); }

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

	private String run(Minecraft mc, String[] a) throws Exception {
		switch (a[0]) {
			case "emote" -> Modules.EMOTES.play(com.epicstudios.epiclauncher.client.mods.Emotes.ALL[Integer.parseInt(a[1])]);
			case "emotes" -> Game.I.show(new com.epicstudios.epiclauncher.client.ui.EmotePage());
			case "aura" -> { // aura <cape>: two seconds of it around the player at once
				try {
					java.lang.reflect.Method m = com.epicstudios.epiclauncher.client.mods.Aura.class.getDeclaredMethod("tick", double.class, double.class, double.class, int.class);
					m.setAccessible(true);
					double[] at = Game.I.body(Game.I.playerId());
					for (com.epicstudios.epiclauncher.client.mods.CapeArt c : com.epicstudios.epiclauncher.client.mods.EpicCapes.ALL) if (c.id.equals(a[1])) for (int i = 0; i < 40; i++) m.invoke(c.aura, at[0], at[1], at[2], i);
				} catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
			}
			case "menu" -> Game.I.show(new EpicMenu(null, a.length > 1 ? Modules.find(a[1]) : null));
			case "lan" -> { return "port " + Game.I.openLan(); } // like Open to LAN
			case "friends" -> Game.I.show(new com.epicstudios.epiclauncher.client.ui.FriendsPage(null));
			case "kick" -> Game.I.show(new com.epicstudios.epiclauncher.client.ui.KickPage(null));
			case "invite" -> { return String.valueOf(com.epicstudios.epiclauncher.client.Friends.invite(a[1])); } // invite <friend code>: opens the world
			case "ask" -> com.epicstudios.epiclauncher.client.Friends.ask(a[1], "to", a[2]); // ask join|kick|accept... <friend code>
			case "hudedit" -> Game.I.show(new HudEditor(null));
			case "rewinds" -> Game.I.show(new RewindListPage(null));
			case "inv" -> mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
			case "pause" -> mc.setScreen(new net.minecraft.client.gui.screens.PauseScreen(true));
			case "close" -> mc.setScreen(null);
			case "on" -> { for (Module m : Modules.ALL) if (a[1].equals("all") || m.id.equals(a[1])) m.setEnabled(true); }
			case "off" -> { for (Module m : Modules.ALL) if (a[1].equals("all") && !m.id.equals("rewind") || m.id.equals(a[1])) m.setEnabled(false); }
			case "chat" -> mc.player.chat("/" + String.join(" ", java.util.Arrays.copyOfRange(a, 1, a.length)));
			case "key" -> {
				for (var k : mc.options.keyMappings) if (k.getName().equals(names().getOrDefault(a[1], a[1]))) { if (a[2].equals("click")) net.minecraft.client.KeyMapping.click(com.mojang.blaze3d.platform.InputConstants.getKey(k.saveString())); else k.setDown(a[2].equals("down")); }
			}
			case "f5" -> Game.I.perspective(Integer.parseInt(a[1])); // 0: own eyes, 1: from behind, 2: from the front
			case "look" -> { mc.player.yRot = Float.parseFloat(a[1]); mc.player.xRot = Float.parseFloat(a[2]); }
			case "state" -> { return "level=" + (mc.level != null) + " screen=" + Game.I.screen() + " fps=" + Game.I.fps() + (mc.player == null ? "" : " pos=" + mc.player.position()); }
			case "call" -> { return String.valueOf(Class.forName(a[1]).getMethod(a[2]).invoke(null)); }
			case "connect" -> mc.setScreen(new net.minecraft.client.gui.screens.ConnectScreen(new net.minecraft.client.gui.screens.TitleScreen(), mc, a[1].split(":")[0], Integer.parseInt(a[1].split(":")[1])));
			case "respawn" -> { mc.player.respawn(); mc.setScreen(null); }
			case "newworld" -> {
				var reg = net.minecraft.core.RegistryAccess.builtin();
				mc.createLevel("test" + System.currentTimeMillis(), new net.minecraft.world.level.LevelSettings("Test", net.minecraft.world.level.GameType.SURVIVAL, false, net.minecraft.world.Difficulty.NORMAL, true,
					new net.minecraft.world.level.GameRules(), net.minecraft.world.level.DataPackConfig.DEFAULT), reg, net.minecraft.world.level.levelgen.WorldGenSettings.makeDefault(
					reg.registryOrThrow(net.minecraft.core.Registry.DIMENSION_TYPE_REGISTRY), reg.registryOrThrow(net.minecraft.core.Registry.BIOME_REGISTRY), reg.registryOrThrow(net.minecraft.core.Registry.NOISE_GENERATOR_SETTINGS_REGISTRY)));
			}
			case "disconnect" -> com.epicstudios.epiclauncher.client.rewind.Rewind16.quitWorld();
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
			case "packs" -> { return com.epicstudios.epiclauncher.client.rewind.Rewind.I.packs() + " loading=" + com.epicstudios.epiclauncher.client.rewind.Rewind.I.loading() + " shaders=" + com.epicstudios.epiclauncher.client.rewind.ShaderPacks.inUse(); }
			case "quit" -> mc.stop();
			default -> { return "unknown"; }
		}
		return "ok";
	}

	private static Module find(String id) {
		return Modules.ALL.stream().filter(m -> m.id.equals(id)).findFirst().orElseThrow();
	}
}
