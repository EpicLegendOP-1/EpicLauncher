package com.epicstudios.epiclauncher.client.rewind;

import com.epicstudios.epiclauncher.Gfx;
import com.epicstudios.epiclauncher.platform.GfxImpl;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import com.epicstudios.epiclauncher.platform.Looks;
import com.epicstudios.epiclauncher.platform.GameSounds;
import com.epicstudios.epiclauncher.platform.PageScreen;
import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import io.netty.util.concurrent.Future;
import io.netty.util.concurrent.GenericFutureListener;
import java.io.IOException;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.Input;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.*;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Plays a recording back inside the real game: the saved packets go through Minecraft's own network
 * code, so the world, players and effects look exactly like they did, and the camera can go anywhere.
 * Playback keeps the time and reads the file.
 */
public final class Replay extends Playback {
	private static final Minecraft mc = Minecraft.getInstance();
	/** Would open screens, change whose eyes we see through, or show pop-ups. */
	private static final Set<Class<?>> IGNORED = new HashSet<>(Arrays.<Class<?>>asList(ClientboundContainerClosePacket.class, ClientboundOpenBookPacket.class, ClientboundOpenSignEditorPacket.class,
		ClientboundHorseScreenOpenPacket.class, ClientboundPlayerCombatPacket.class, ClientboundDisconnectPacket.class, ClientboundResourcePackPacket.class, ClientboundSelectAdvancementsTabPacket.class,
		ClientboundPlaceGhostRecipePacket.class, ClientboundRecipePacket.class, ClientboundSetCameraPacket.class, ClientboundCustomPayloadPacket.class, ClientboundKeepAlivePacket.class, ClientboundAwardStatsPacket.class));
	/** Short-lived effects that would pile up while jumping through the recording. */
	private static final Set<Class<?>> MOMENTARY = new HashSet<>(Arrays.<Class<?>>asList(ClientboundLevelParticlesPacket.class, ClientboundSoundPacket.class, ClientboundSoundEntityPacket.class,
		ClientboundCustomSoundPacket.class, ClientboundStopSoundPacket.class, ClientboundLevelEventPacket.class, ClientboundExplodePacket.class, ClientboundUpdateAdvancementsPacket.class, ClientboundBlockDestructionPacket.class));

	private final CameraType oldCamera = mc.options.getCameraType();
	private ClientPacketListener handler;
	/** The container the last packet opened, and the screen that is drawn now. */
	private Screen offered, shown;

	Replay(Recording recording, Project project) {
		super(recording, project);
	}

	/** The replay that is open in the editor, or null in normal play. */
	public static Replay active() {
		return (Replay) Playback.active();
	}

	/** Called for every screen the game wants to open. While a replay is open only the editor's own may; containers are kept to be drawn. */
	public static boolean takesScreen(Screen screen) {
		Replay r = active();
		if (r == null || !r.blocksScreen(screen instanceof PageScreen ? ((PageScreen) screen).page : screen)) return false;
		if (screen instanceof AbstractContainerScreen) r.offered = screen;
		return true;
	}

	// ---- connection ----

	/** There is no server, so whatever the game sends goes nowhere. */
	private static final class Nowhere extends Connection {
		Nowhere() { super(PacketFlow.CLIENTBOUND); }

		@Override public void send(Packet<?> p) {}

		@Override public void send(Packet<?> p, GenericFutureListener<? extends Future<? super Void>> done) {}

		@Override public void disconnect(Component reason) {}
	}

	@Override
	protected void connect() {
		handler = new ClientPacketListener(mc, new PageScreen(editor), new Nowhere(), new GameProfile(UUID.fromString(recording.meta.uuid), recording.meta.player));
	}

	@Override
	@SuppressWarnings("unchecked")
	protected void packet(byte[] data) {
		String name = "decode";
		try {
			FriendlyByteBuf b = new FriendlyByteBuf(Unpooled.wrappedBuffer(data));
			Packet<?> p = ConnectionProtocol.PLAY.createPacket(PacketFlow.CLIENTBOUND, b.readVarInt());
			if (p == null || IGNORED.contains(p.getClass()) || seeking() && MOMENTARY.contains(p.getClass())) return;
			name = p.getClass().getSimpleName();
			p.read(b);
			if (p instanceof ClientboundGameEventPacket) {
				ClientboundGameEventPacket.Type t = ((ClientboundGameEventPacket) p).getEvent();
				if (t == ClientboundGameEventPacket.WIN_GAME || t == ClientboundGameEventPacket.DEMO_EVENT) return;
			}
			((Packet<ClientGamePacketListener>) p).handle(handler);
		} catch (IOException | RuntimeException e) {
			warn(name, e);
		}
	}

	@Override
	protected void item(int slot, byte[] data) {
		mc.player.inventory.setItem(slot, stack(data));
	}

	private static ItemStack stack(byte[] data) {
		return new FriendlyByteBuf(Unpooled.wrappedBuffer(data)).readItem();
	}

	@Override
	protected void event(int type, long pos, int data) {
		mc.level.levelEvent(null, type, BlockPos.of(pos), data);
	}

	@Override
	protected void sound(String event, String category, float volume, float pitch, double x, double y, double z) {
		GameSounds.play(event, category, volume, pitch, x, y, z);
	}

	@Override
	protected void disconnect() {
		offered = shown = null;
		if (mc.level != null || mc.getConnection() != null) mc.clearLevel(new PageScreen(editor));
	}

	@Override
	protected void look(String name) {
		Looks.set(name);
	}

	@Override
	protected void restore() {
		mc.options.setCameraType(oldCamera);
	}

	@Override
	protected boolean inWorld() {
		return mc.level != null && mc.player != null;
	}

	@Override
	protected void gameTick() {
		mc.tick();
	}

	@Override
	protected void clearChat() {
		mc.gui.getChat().clearMessages(false);
	}

	// ---- screens ----

	@Override
	protected void showScreen(String kind) {
		LocalPlayer p = mc.player;
		Screen s = null;
		if (kind.equals("inventory")) s = new InventoryScreen(p);
		else if (kind.equals("creative")) s = new CreativeModeInventoryScreen(p);
		else if (kind.equals("container")) s = offered;
		else if (kind.equals("pause")) s = new PauseScreen(true);
		else if (kind.startsWith("chat:")) s = new ChatScreen(kind.substring(5));
		if (!kind.equals("container")) offered = null;
		shown = s;
		p.containerMenu = s instanceof AbstractContainerScreen ? ((AbstractContainerScreen<?>) s).getMenu() : p.inventoryMenu;
		if (s == null) p.inventory.setCarried(ItemStack.EMPTY);
		else s.init(mc, mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
	}

	@Override
	protected void menuItem(int slot, byte[] data) {
		if (!(shown instanceof AbstractContainerScreen)) return;
		AbstractContainerMenu m = ((AbstractContainerScreen<?>) shown).getMenu();
		ItemStack stack = stack(data);
		if (slot < 0) mc.player.inventory.setCarried(stack);
		else if (slot < m.slots.size()) m.getSlot(slot).set(stack);
	}

	@Override
	protected boolean drawScreen(Gfx g, int mouseX, int mouseY) {
		if (shown == null) return false;
		if (shown.width != g.width() || shown.height != g.height()) shown.resize(mc, g.width(), g.height());
		((GfxImpl) g).screen(shown, mouseX, mouseY);
		return true;
	}

	// ---- the player ----

	@Override
	protected void applySample() {
		LocalPlayer p = mc.player;
		if (p == null || cur == null) return;
		if (cur.slot < 9) p.inventory.selected = cur.slot;
		moveVehicle();
		if (seeking()) placeSelf(p);
	}

	private void moveVehicle() {
		if (cur == null || !cur.has(Sample.VEHICLE) || mc.level == null) return;
		Entity v = mc.level.getEntity(cur.vehicle);
		if (v == null) return;
		v.setPos(cur.vx, cur.vy, cur.vz);
		v.yRot = cur.vyaw;
		v.xRot = cur.vpitch;
	}

	private void placeSelf(LocalPlayer p) {
		Sample s = cur;
		p.setPos(s.x, s.y, s.z);
		p.yRot = s.yaw;
		p.xRot = s.pitch;
		p.setYHeadRot(s.head);
		p.setYBodyRot(s.body);
		still(p);
	}

	/** The player was here a tick ago too, so nothing slides. */
	private static void still(LocalPlayer p) {
		p.xo = p.xOld = p.getX();
		p.yo = p.yOld = p.getY();
		p.zo = p.zOld = p.getZ();
		p.yRotO = p.yRot;
		p.xRotO = p.xRot;
	}

	// ---- hooks ----

	/** End of a game tick while a replay is open. */
	public void endTick() {
		mc.getToasts().clear();
		moveVehicle();
	}

	/** Runs before the replayed player's own tick: gives it the recorded movement and actions. */
	public void beforePlayerTick(LocalPlayer p) {
		if (cur == null) return;
		if (p.input.getClass() != Input.class) p.input = new Input();
		p.input.up = (cur.flags & 1) != 0;
		p.input.down = (cur.flags & 2) != 0;
		p.input.left = (cur.flags & 4) != 0;
		p.input.right = (cur.flags & 8) != 0;
		p.input.jumping = (cur.flags & 16) != 0;
		p.input.shiftKeyDown = (cur.flags & 32) != 0;
		p.abilities.flying = cur.has(Sample.FLYING);
		p.yRot = cur.yaw;
		p.xRot = cur.pitch;
		Vec3 d = new Vec3(cur.x - p.getX(), cur.y - p.getY(), cur.z - p.getZ());
		if (d.lengthSqr() > 100) {
			p.setPos(cur.x, cur.y, cur.z);
			still(p);
			d = Vec3.ZERO;
		}
		// letting the game move the player keeps footsteps and view bobbing
		p.setDeltaMovement(cur.has(Sample.GROUND) ? d.add(0, -0.08, 0) : d);
		if (cur.has(Sample.SWING) && !settling()) {
			p.swinging = false;
			p.swing(cur.has(Sample.SWING_OFFHAND) ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
		}
		if (cur.has(Sample.ATTACK)) p.resetAttackStrengthTicker();
		boolean use = cur.has(Sample.USING);
		if (use && !p.isUsingItem()) p.startUsingItem(cur.has(Sample.USING_OFFHAND) ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
		else if (!use && p.isUsingItem()) p.stopUsingItem();
	}

	public void afterPlayerTick(LocalPlayer p) {
		if (cur == null) return;
		if (!p.isPassenger()) p.setPos(cur.x, cur.y, cur.z);
		p.yRot = cur.yaw;
		p.xRot = cur.pitch;
		p.setYHeadRot(cur.head);
		p.setYBodyRot(cur.body);
		p.setSprinting(cur.has(Sample.SPRINT));
		p.setOnGround(cur.has(Sample.GROUND));
		Pose[] poses = Pose.values();
		if (cur.pose < poses.length) p.setPose(poses[cur.pose]);
	}

	// ---- camera ----

	@Override
	protected float ownFov() {
		return (float) mc.options.fov;
	}

	@Override
	protected void view(int perspective, float yaw, float pitch) {
		mc.options.setCameraType(CameraType.values()[perspective]);
		LocalPlayer p = mc.player;
		p.yRot = yaw;
		p.yRotO = yaw;
		p.xRot = pitch;
		p.xRotO = pitch;
	}

	@Override
	protected double[] eye(float partial) {
		LocalPlayer p = mc.player;
		return new double[] {Mth.lerp(partial, p.xo, p.getX()), Mth.lerp(partial, p.yo, p.getY()) + p.getEyeHeight(), Mth.lerp(partial, p.zo, p.getZ())};
	}

	@Override
	protected double room(double[] eye, double[] to, double distance) {
		Vec3 from = new Vec3(eye[0], eye[1], eye[2]);
		HitResult hit = mc.level.clip(new ClipContext(from, new Vec3(to[0], to[1], to[2]), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, mc.player));
		return hit.getType() == HitResult.Type.MISS ? 1 : Math.max(0.1, (hit.getLocation().distanceTo(from) - 0.25) / distance);
	}
}
