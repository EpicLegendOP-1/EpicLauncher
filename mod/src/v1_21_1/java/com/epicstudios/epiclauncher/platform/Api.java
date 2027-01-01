package com.epicstudios.epiclauncher.platform;

import com.epicstudios.epiclauncher.Bridge;
import com.epicstudios.epiclauncher.client.mixin.look.LookInvoker;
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
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector4f;

/** The small calls of Api for Minecraft 1.21 and 1.21.1. */
public final class Api {
	private Api() {}

	private static final Minecraft mc = Minecraft.getInstance();

	public static String version() { return SharedConstants.getCurrentVersion().getName(); }

	public static float yaw(Camera c) { return c.getYRot(); }

	public static float pitch(Camera c) { return c.getXRot(); }

	public static Vec3 pos(Camera c) { return c.getPosition(); }

	public static UUID id(PlayerInfo player) { return player.getProfile().getId(); }

	public static Item item(String id) { return BuiltInRegistries.ITEM.get(ResourceLocation.withDefaultNamespace(id)); }

	public static float cooldown(ItemStack stack) { return mc.player.getCooldowns().getCooldownPercent(stack.getItem(), 0); }

	public static String dimension() { return mc.level.dimension().location().getPath(); }

	/** The id of the biome the player is in, or null. */
	public static String biome() { return mc.level.getBiome(mc.player.blockPosition()).unwrapKey().map(k -> k.location().getPath()).orElse(null); }

	public static BlockPos spawn() { return mc.level.getSharedSpawnPos(); }

	public static DeltaTracker timer() { return mc.getTimer(); }

	/** The field of view the world was last drawn with (see FovMixin). */
	public static double fov = 70;

	/** Where a point of the world is on the screen, from -1 to 1. */
	public static Vec3 toScreen(Vec3 point) {
		Camera cam = mc.gameRenderer.getMainCamera();
		Vec3 d = point.subtract(cam.getPosition());
		Matrix4f m = mc.gameRenderer.getProjectionMatrix(fov).mul(new Matrix4f().rotation(cam.rotation().conjugate(new Quaternionf())));
		Vector4f v = m.transform(new Vector4f((float) d.x, (float) d.y, (float) d.z, 1));
		return new Vec3(v.x / v.w, v.y / v.w, v.z / v.w);
	}

	public static boolean ctrl() { return Screen.hasControlDown(); }

	public static int slot(Inventory inv) { return inv.selected; }

	public static void slot(Inventory inv, int slot) { inv.selected = slot; }

	/** The movement keys as bits: forward, back, left, right, jump, sneak, sprint. */
	public static int keys(LocalPlayer p) {
		Input k = p.input;
		return (k.up ? 1 : 0) | (k.down ? 2 : 0) | (k.left ? 4 : 0) | (k.right ? 8 : 0) | (k.jumping ? 16 : 0) | (k.shiftKeyDown ? 32 : 0) | (mc.options.keySprint.isDown() ? 64 : 0);
	}

	/** Lets a replay hold the movement keys instead of the keyboard. */
	public static void keys(LocalPlayer p, int f) {
		if (p.input.getClass() != Input.class) p.input = new Input();
		Input k = p.input;
		k.up = (f & 1) != 0;
		k.down = (f & 2) != 0;
		k.left = (f & 4) != 0;
		k.right = (f & 8) != 0;
		k.jumping = (f & 16) != 0;
		k.shiftKeyDown = (f & 32) != 0;
	}

	public static long gameTime(ClientboundSetTimePacket p) { return p.getGameTime(); }

	public static void quitWorld() {
		boolean local = mc.isLocalServer();
		mc.level.disconnect();
		if (local) mc.disconnect(new net.minecraft.client.gui.screens.GenericMessageScreen(net.minecraft.network.chat.Component.translatable("menu.savingLevel")));
		else mc.disconnect();
		mc.setScreen(new TitleScreen());
	}

	public static float mouseX() { return (float) (mc.mouseHandler.xpos() * mc.getWindow().getGuiScaledWidth() / mc.getWindow().getScreenWidth()); }

	public static float mouseY() { return (float) (mc.mouseHandler.ypos() * mc.getWindow().getGuiScaledHeight() / mc.getWindow().getScreenHeight()); }

	public static void press(AbstractButton b) { b.onPress(); }

	public interface Click {
		void at(double x, double y, int button);
	}

	/** Sends every click on a screen to "to" instead. */
	public static void takeClicks(Screen screen, Click to) {
		ScreenMouseEvents.allowMouseClick(screen).register((s, x, y, button) -> {
			to.at(x, y, button);
			return false;
		});
	}

	/** Shows the world through one of our post effects, or none when "name" is empty. */
	public static void look(String name) {
		ResourceLocation file = ResourceLocation.fromNamespaceAndPath("epiclauncher", "shaders/post/" + name + ".json");
		PostChain now = mc.gameRenderer.currentEffect();
		if (name.isEmpty()) mc.gameRenderer.shutdownEffect();
		else if (now == null || !now.getName().equals(file.toString())) ((LookInvoker) mc.gameRenderer).epic$look(file);
	}

	public static Screen chat(String text) { return new ChatScreen(text); }

	public static void open(Screen s, int width, int height) { s.init(mc, width, height); }

	public static void resize(Screen s, int width, int height) { s.resize(mc, width, height); }

	public static User user(Bridge.Credentials c, UUID uuid, String token) {
		return new User(c.name(), uuid, token, Optional.empty(), Optional.empty(), c.microsoft() ? User.Type.MSA : User.Type.LEGACY);
	}

	public static Object profile(UUID uuid) { return mc.getMinecraftSessionService().fetchProfile(uuid, true); }

	/** The same settings, but with these parts of the skin. */
	public static net.minecraft.server.level.ClientInformation parts(net.minecraft.server.level.ClientInformation i, int bits) {
		return new net.minecraft.server.level.ClientInformation(i.language(), i.viewDistance(), i.chatVisibility(), i.chatColors(), bits, i.mainHand(), i.textFilteringEnabled(), i.allowsListing());
	}
}
