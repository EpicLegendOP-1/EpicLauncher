package com.epicstudios.epiclauncher.legacy;

import com.epicstudios.epiclauncher.legacy.mixin.LookInvoker;
import com.mojang.blaze3d.platform.GLX;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.ShaderEffect;
import net.minecraft.util.Identifier;
import com.epicstudios.epiclauncher.Gfx;
import com.epicstudios.epiclauncher.client.Page;
import com.epicstudios.epiclauncher.client.rewind.Playback;
import com.epicstudios.epiclauncher.client.rewind.Project;
import com.epicstudios.epiclauncher.client.rewind.Recording;
import com.epicstudios.epiclauncher.client.rewind.Sample;
import com.epicstudios.epiclauncher.legacy.mixin.ClientTickAccessor;
import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.platform.GlStateManager;
import io.netty.buffer.Unpooled;
import io.netty.util.concurrent.GenericFutureListener;
import java.io.IOException;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.CreativeInventoryScreen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.screen.ingame.SurvivalInventoryScreen;
import net.minecraft.client.input.Input;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.util.Window;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemStack;
import net.minecraft.entity.player.ClientPlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.ClientConnection;
import net.minecraft.network.NetworkSide;
import net.minecraft.network.NetworkState;
import net.minecraft.network.Packet;
import net.minecraft.network.packet.s2c.play.*;
import net.minecraft.text.Text;
import net.minecraft.util.PacketByteBuf;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/** Hands the saved packets to Minecraft's own network code. Playback keeps the time and reads the file. */
public final class LegacyReplay extends Playback {
	/** Would open screens, change whose eyes we see through, or show pop-ups. */
	private static final Set<Class<?>> IGNORED = new HashSet<Class<?>>(Arrays.<Class<?>>asList(SignEditorOpenS2CPacket.class, DisconnectS2CPacket.class, ResourcePackSendS2CPacket.class, SetCameraEntityS2CPacket.class, CombatEventS2CPacket.class,
		CustomPayloadS2CPacket.class, StatsUpdateS2CPacket.class, KeepAliveS2CPacket.class));
	private static final Set<Class<?>> MOMENTARY = new HashSet<Class<?>>(Arrays.asList(Old.MOMENTARY));

	private final MinecraftClient mc = MinecraftClient.getInstance();
	private final int oldPerspective = mc.options.perspective;
	private final Page editor;
	private ClientPlayNetworkHandler handler;
	private double[] camera;
	private Eye eye;
	/** The chest or other container the last packet opened, and the screen that is shown. */
	private Screen offered, shown;

	LegacyReplay(Recording recording, Project project, Page editor) {
		super(recording, project);
		this.editor = editor;
	}

	/** The replay that is open in the editor, or null in normal play. */
	public static LegacyReplay active() { return (LegacyReplay) Playback.active(); }

	// ---- connection ----

	/** There is no server, so whatever the game sends goes nowhere. */
	@SuppressWarnings("rawtypes")
	private static final class Nowhere extends ClientConnection {
		Nowhere() { super(NetworkSide.CLIENTBOUND); }

		@Override public void send(Packet p) {}

		@Override public void send(Packet p, GenericFutureListener l, GenericFutureListener... more) {}

		@Override public void disconnect(Text reason) {}
	}

	@Override
	protected void connect() {
		handler = new ClientPlayNetworkHandler(mc, new PageScreen(editor), new Nowhere(), new GameProfile(UUID.fromString(recording.meta.uuid), recording.meta.player));
	}

	@Override
	@SuppressWarnings({"unchecked", "rawtypes"})
	protected void packet(byte[] data) {
		String name = "decode";
		try {
			PacketByteBuf b = new PacketByteBuf(Unpooled.wrappedBuffer(data));
			Packet p = NetworkState.PLAY.createPacket(NetworkSide.CLIENTBOUND, b.readVarInt());
			if (p == null || IGNORED.contains(p.getClass()) || seeking() && MOMENTARY.contains(p.getClass())) return;
			name = p.getClass().getSimpleName();
			p.read(b);
			// 4: the credits, 5: messages of the demo
			if (p instanceof GameStateChangeS2CPacket && (((GameStateChangeS2CPacket) p).getChangeType() == 4 || ((GameStateChangeS2CPacket) p).getChangeType() == 5)) return;
			p.apply(handler);
		} catch (Exception e) {
			warn(name, e);
		}
	}

	@Override
	protected void item(int slot, byte[] data) throws IOException {
		mc.player.inventory.setInvStack(slot, new PacketByteBuf(Unpooled.wrappedBuffer(data)).readItemStack());
	}

	@Override
	protected void event(int type, long pos, int data) { mc.world.syncGlobalEvent(type, BlockPos.fromLong(pos), data); }

	@Override
	protected void disconnect() {
		if (mc.world != null) mc.connect(null);
		eye = null;
		offered = shown = null;
		camera = null;
	}

	private static String look = "";
	/** The picture the effect was made for; an export draws into another one. */
	private static Framebuffer lookOn;

	@Override
	protected void look(String name) {
		if (name.isEmpty() && look.isEmpty()) return;
		look = name;
		if (!GLX.supportsFbo() || !GLX.areShadersSupported()) return;
		ShaderEffect now = mc.gameRenderer.getShader();
		Identifier file = new Identifier("epiclauncher", "shaders/post/" + name + ".json");
		if (name.isEmpty()) mc.gameRenderer.disableShader();
		else if (now == null || lookOn != mc.getFramebuffer() || !now.getName().equals(file.toString())) ((LookInvoker) mc.gameRenderer).epic$look(file);
		lookOn = mc.getFramebuffer();
	}

	@Override
	protected void restore() { mc.options.perspective = oldPerspective; }

	@Override
	protected boolean inWorld() { return mc.world != null && mc.player != null; }

	@Override
	protected void gameTick() { mc.tick(); }

	@Override
	protected void clearChat() { Old.clearChat(); }

	// ---- screens ----

	/** A packet wanted to open this screen; it is only drawn, the editor stays open. */
	public void offer(Screen s) {
		if (!(s instanceof HandledScreen)) return;
		offered = s;
		mc.player.openScreenHandler = ((HandledScreen) s).screenHandler; // the next packets fill it
	}

	@Override
	protected void showScreen(String kind) {
		ClientPlayerEntity p = mc.player;
		Screen s = null;
		if (kind.equals("inventory")) s = new SurvivalInventoryScreen(p);
		else if (kind.equals("creative")) s = new CreativeInventoryScreen(p);
		else if (kind.equals("container")) s = offered;
		else if (kind.equals("pause")) s = new GameMenuScreen();
		else if (kind.startsWith("chat:")) s = new ChatScreen(kind.substring(5));
		if (!kind.equals("container")) offered = null;
		shown = s;
		p.openScreenHandler = s instanceof HandledScreen ? ((HandledScreen) s).screenHandler : p.playerScreenHandler;
		if (s == null) {
			p.inventory.setCursorStack(Old.EMPTY);
			return;
		}
		Window w = new Window(mc);
		s.init(mc, w.getWidth(), w.getHeight());
	}

	@Override
	protected void menuItem(int slot, byte[] data) throws IOException {
		ItemStack s = new PacketByteBuf(Unpooled.wrappedBuffer(data)).readItemStack();
		if (slot < 0) mc.player.inventory.setCursorStack(s);
		else if (shown instanceof HandledScreen && slot < ((HandledScreen) shown).screenHandler.slots.size()) ((HandledScreen) shown).screenHandler.getSlot(slot).setStack(s);
	}

	@Override
	protected boolean drawScreen(Gfx g, int mouseX, int mouseY) {
		if (shown == null) return false;
		if (shown.width != g.width() || shown.height != g.height()) shown.resize(mc, g.width(), g.height());
		GlStateManager.color(1, 1, 1, 1);
		GlStateManager.enableDepthTest();
		shown.render(mouseX, mouseY, 0);
		GlStateManager.disableLighting();
		GlStateManager.disableDepthTest();
		GlStateManager.enableBlend();
		GlStateManager.blendFuncSeparate(770, 771, 1, 0);
		return true;
	}

	// ---- the player ----

	@Override
	protected void applySample() {
		ClientPlayerEntity p = mc.player;
		if (p == null || cur == null) return;
		if (cur.slot < 9) p.inventory.selectedSlot = cur.slot;
		moveVehicle();
		if (seeking()) place(p);
	}

	private void moveVehicle() {
		if (cur == null || !cur.has(Sample.VEHICLE) || mc.world == null) return;
		Entity v = mc.world.getEntityById(cur.vehicle);
		if (v == null) return;
		v.updatePosition(cur.vx, cur.vy, cur.vz);
		v.yaw = cur.vyaw;
		v.pitch = cur.vpitch;
	}

	private void place(ClientPlayerEntity p) {
		p.refreshPositionAndAngles(cur.x, cur.y, cur.z, cur.yaw, cur.pitch);
		p.headYaw = p.prevHeadYaw = cur.head;
		p.bodyYaw = p.prevBodyYaw = cur.body;
	}

	/** End of a game tick while a replay is open. */
	public void endTick() {
		Old.clearToasts();
		moveVehicle();
	}

	/** Runs before the replayed player's own tick: gives it the recorded movement and actions. */
	public void beforePlayerTick(ClientPlayerEntity p) {
		if (cur == null) return;
		if (p.input.getClass() != Input.class) p.input = new Input();
		p.input.sneaking = (cur.flags & 32) != 0;
		p.abilities.flying = cur.has(Sample.FLYING);
		p.yaw = cur.yaw;
		p.pitch = cur.pitch;
		double dx = cur.x - p.x, dy = cur.y - p.y, dz = cur.z - p.z;
		if (dx * dx + dy * dy + dz * dz > 100) {
			place(p);
			dx = dy = dz = 0;
		}
		// letting the game move the player keeps footsteps and view bobbing
		p.velocityX = dx;
		p.velocityY = cur.has(Sample.GROUND) ? dy - 0.08 : dy;
		p.velocityZ = dz;
		if (cur.has(Sample.SWING) && !settling()) {
			p.handSwinging = false;
			Old.swing(p);
		}
		boolean use = cur.has(Sample.USING);
		if (use && !Old.using(p)) Old.use(p);
		else if (!use && Old.using(p)) Old.stopUsing(p);
	}

	public void afterPlayerTick(ClientPlayerEntity p) {
		if (cur == null) return;
		if (Old.vehicle(p) == null) p.updatePosition(cur.x, cur.y, cur.z);
		p.yaw = cur.yaw;
		p.pitch = cur.pitch;
		p.headYaw = cur.head;
		p.bodyYaw = cur.body;
		p.setSprinting(cur.has(Sample.SPRINT));
		p.onGround = cur.has(Sample.GROUND);
	}

	// ---- camera ----

	/** Minecraft draws everything around an entity, so the free camera is one that isn't in the world. */
	private static final class Eye extends Entity {
		Eye(World world) { super(world); }

		@Override protected void initDataTracker() {}

		@Override protected void readCustomDataFromNbt(NbtCompound nbt) {}

		@Override protected void writeCustomDataToNbt(NbtCompound nbt) {}

		@Override public float getEyeHeight() { return 0; }
	}

	/** Position and angles of the free camera, or null in normal play and in the player's view. */
	public static double[] freeCamera() {
		LegacyReplay r = active();
		return r == null ? null : r.camera;
	}

	/** Only while the world is drawn; for everything else the player stays the camera. */
	public void beginWorld(float partial) {
		beforeDraw(partial);
		camera = camera(partial);
		if (camera == null) return;
		if (eye == null || eye.world != mc.world) eye = new Eye(mc.world);
		eye.refreshPositionAndAngles(camera[0], camera[1], camera[2], (float) camera[3], (float) camera[4]);
		eye.chunkX = (int) Math.floor(camera[0] / 16);
		eye.chunkY = (int) Math.floor(camera[1] / 16);
		eye.chunkZ = (int) Math.floor(camera[2] / 16);
		((ClientTickAccessor) mc).epic$camera(eye);
	}

	public void endWorld() {
		if (camera != null) ((ClientTickAccessor) mc).epic$camera(mc.player);
	}

	@Override
	protected float ownFov() { return MinecraftClient.getInstance().options.fov; }

	@Override
	protected void view(int perspective, float yaw, float pitch) {
		mc.options.perspective = perspective;
		ClientPlayerEntity p = mc.player;
		p.yaw = p.prevYaw = yaw;
		p.pitch = p.prevPitch = pitch;
	}

	@Override
	protected double[] eye(float t) {
		ClientPlayerEntity p = mc.player;
		return new double[] {p.prevX + (p.x - p.prevX) * t, p.prevY + (p.y - p.prevY) * t + p.getEyeHeight(), p.prevZ + (p.z - p.prevZ) * t};
	}

	@Override
	protected double room(double[] eye, double[] to, double distance) {
		Vec3d from = new Vec3d(eye[0], eye[1], eye[2]);
		BlockHitResult hit = mc.world.rayTrace(from, new Vec3d(to[0], to[1], to[2]), false, true, false);
		return hit == null || hit.type == BlockHitResult.Type.MISS ? 1 : Math.max(0.1, (hit.pos.distanceTo(from) - 0.25) / distance);
	}
}
