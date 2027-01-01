package com.epicstudios.epiclauncher.platform;

import com.epicstudios.epiclauncher.Bridge;
import com.epicstudios.epiclauncher.client.mixin.look.LookInvoker;
import com.mojang.authlib.minecraft.UserApiService;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.SharedConstants;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Small calls that have another name or shape before Minecraft 1.21.11 (older targets have their own Api). */
public final class Api {
	private Api() {}

	private static final Minecraft mc = Minecraft.getInstance();

	public static String version() { return SharedConstants.getCurrentVersion().name(); }

	public static float yaw(Camera c) { return c.yRot(); }

	public static float pitch(Camera c) { return c.xRot(); }

	public static Vec3 pos(Camera c) { return c.position(); }

	public static UUID id(PlayerInfo player) { return player.getProfile().id(); }

	public static Item item(String id) { return BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace(id)); }

	public static float cooldown(ItemStack stack) { return mc.player.getCooldowns().getCooldownPercent(stack, 0); }

	public static String dimension() { return mc.level.dimension().identifier().getPath(); }

	/** The id of the biome the player is in, or null. */
	public static String biome() { return mc.level.getBiome(mc.player.blockPosition()).unwrapKey().map(k -> k.identifier().getPath()).orElse(null); }

	public static BlockPos spawn() { return mc.level.getRespawnData().pos(); }

	public static DeltaTracker timer() { return mc.getDeltaTracker(); }

	/** Where a point of the world is on the screen, from -1 to 1. */
	public static Vec3 toScreen(Vec3 point) { return mc.gameRenderer.projectPointToScreen(point); }

	public static boolean ctrl() { return mc.hasControlDown(); }

	public static int slot(Inventory inv) { return inv.getSelectedSlot(); }

	public static void slot(Inventory inv, int slot) { inv.setSelectedSlot(slot); }

	/** The movement keys as bits: forward, back, left, right, jump, sneak, sprint. */
	public static int keys(LocalPlayer p) {
		Input k = p.input.keyPresses;
		return (k.forward() ? 1 : 0) | (k.backward() ? 2 : 0) | (k.left() ? 4 : 0) | (k.right() ? 8 : 0) | (k.jump() ? 16 : 0) | (k.shift() ? 32 : 0) | (k.sprint() ? 64 : 0);
	}

	/** Lets a replay hold the movement keys instead of the keyboard. */
	public static void keys(LocalPlayer p, int f) {
		if (p.input.getClass() != ClientInput.class) p.input = new ClientInput();
		p.input.keyPresses = new Input((f & 1) != 0, (f & 2) != 0, (f & 4) != 0, (f & 8) != 0, (f & 16) != 0, (f & 32) != 0, (f & 64) != 0);
	}

	public static long gameTime(ClientboundSetTimePacket p) { return p.gameTime(); }

	public static void quitWorld() { mc.disconnectFromWorld(ClientLevel.DEFAULT_QUIT_MESSAGE); }

	public static float mouseX() { return (float) mc.mouseHandler.getScaledXPos(mc.getWindow()); }

	public static float mouseY() { return (float) mc.mouseHandler.getScaledYPos(mc.getWindow()); }

	public static void press(AbstractButton b) { b.onPress(new MouseButtonInfo(0, 0)); }

	public interface Click {
		void at(double x, double y, int button);
	}

	/** Sends every click on a screen to "to" instead. */
	public static void takeClicks(Screen screen, Click to) {
		ScreenMouseEvents.allowMouseClick(screen).register((s, e) -> {
			to.at(e.x(), e.y(), Platform.button(e.button()));
			return false;
		});
	}

	/** Shows the world through one of our post effects, or none when "name" is empty. */
	public static void look(String name) {
		LookInvoker r = (LookInvoker) mc.gameRenderer;
		Identifier id = Identifier.fromNamespaceAndPath("epiclauncher", name);
		if (name.isEmpty()) r.epic$clear();
		else if (!id.equals(r.epic$look())) r.epic$look(id);
	}

	public static Screen chat(String text) { return new ChatScreen(text, false); }

	public static void open(Screen s, int width, int height) { s.init(width, height); }

	public static void resize(Screen s, int width, int height) { s.resize(width, height); }

	public static User user(Bridge.Credentials c, UUID uuid, String token) { return new User(c.name(), uuid, token, Optional.empty(), Optional.empty()); }

	public static Object profile(UUID uuid) { return mc.services().sessionService().fetchProfile(uuid, true); }

	/** The same settings, but with these parts of the skin. */
	public static net.minecraft.server.level.ClientInformation parts(net.minecraft.server.level.ClientInformation i, int bits) {
		return new net.minecraft.server.level.ClientInformation(i.language(), i.viewDistance(), i.chatVisibility(), i.chatColors(), bits, i.mainHand(), i.textFilteringEnabled(), i.allowsListing(), i.particleStatus());
	}
}
