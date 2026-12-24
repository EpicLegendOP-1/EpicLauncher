package com.epicstudios.epiclauncher.client.rewind;

import com.epicstudios.epiclauncher.Gfx;
import com.epicstudios.epiclauncher.platform.GfxImpl;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import com.epicstudios.epiclauncher.platform.Api;
import com.epicstudios.epiclauncher.platform.GameSounds;
import com.epicstudios.epiclauncher.platform.PageScreen;
import com.epicstudios.epiclauncher.platform.RewindPlatform;
import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import io.netty.channel.Channel;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.ChannelOutboundHandlerAdapter;
import io.netty.channel.ChannelPromise;
import io.netty.channel.SimpleChannelInboundHandler;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientConfigurationPacketListenerImpl;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketListener;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.UnconfiguredPipelineHandler;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.configuration.ConfigurationProtocols;
import net.minecraft.network.protocol.game.ClientboundGameEventPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;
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
	/** Would open screens, talk to the server or show toasts. */
	private static final Set<String> IGNORED = Set.of("container_close", "open_book", "open_sign_editor", "mount_screen_open",
		"horse_screen_open", "player_combat_kill", "disconnect", "show_dialog", "clear_dialog", "resource_pack_push", "resource_pack_pop", "transfer",
		"store_cookie", "cookie_request", "select_advancements_tab", "place_ghost_recipe", "code_of_conduct", "recipe_book_add");
	/** Short-lived effects that would pile up while jumping through the recording. */
	private static final Set<String> MOMENTARY = Set.of("level_particles", "sound", "sound_entity", "stop_sound", "level_event", "explode", "update_advancements", "block_destruction");

	private final CameraType oldCamera = mc.options.getCameraType();
	private Connection connection;
	private EmbeddedChannel channel;
	private boolean joined;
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
		if (r == null || !r.blocksScreen(screen instanceof PageScreen p ? p.page : screen)) return false;
		if (screen instanceof AbstractContainerScreen) r.offered = screen;
		return true;
	}

	// ---- connection ----

	@Override
	protected void connect() {
		joined = false;
		connection = new Connection(PacketFlow.CLIENTBOUND);
		channel = new EmbeddedChannel(new ChannelInitializer<>() {
			@Override
			protected void initChannel(Channel c) {
				c.pipeline().addLast("inbound_config", new UnconfiguredPipelineHandler.Inbound())
					.addLast("epic_discard", new Discard())
					.addLast("epic_apply", new Apply())
					.addLast("packet_handler", connection);
			}
		});
		GameProfile profile = new GameProfile(UUID.fromString(recording.meta.uuid), recording.meta.player);
		connection.setupInboundProtocol(ConfigurationProtocols.CLIENTBOUND,
			new ClientConfigurationPacketListenerImpl(mc, connection, RewindPlatform.cookie(profile, new PageScreen(editor))));
	}

	/** There is no server, so whatever the game sends goes nowhere. */
	private static final class Discard extends ChannelOutboundHandlerAdapter {
		@Override
		public void write(ChannelHandlerContext ctx, Object msg, ChannelPromise promise) {
			if (msg instanceof UnconfiguredPipelineHandler.InboundConfigurationTask) {
				ctx.write(msg, promise);
				return;
			}
			ReferenceCountUtil.release(msg);
			if (!promise.isVoid()) promise.setSuccess();
		}
	}

	private final class Apply extends SimpleChannelInboundHandler<Packet<?>> {
		@Override
		protected void channelRead0(ChannelHandlerContext ctx, Packet<?> packet) {
			apply(packet);
		}

		@Override
		public void exceptionCaught(ChannelHandlerContext ctx, Throwable e) {
			warn("decode", e);
		}
	}

	@SuppressWarnings("unchecked")
	private void apply(Packet<?> packet) {
		String id = packet.type().id().getPath();
		if (IGNORED.contains(id) || seeking() && MOMENTARY.contains(id) || joined && id.equals("custom_payload")) return;
		if (packet instanceof ClientboundGameEventPacket e && e.getEvent() == ClientboundGameEventPacket.WIN_GAME) return;
		try {
			((Packet<PacketListener>) packet).handle(connection.getPacketListener());
		} catch (RuntimeException e) {
			warn(id, e);
		}
	}

	@Override
	protected void packet(byte[] data) {
		if (channel.isOpen()) channel.writeInbound((Object) Unpooled.wrappedBuffer(data));
		if (!joined && inWorld()) joined = true;
	}

	@Override
	protected void item(int slot, byte[] data) {
		mc.player.getInventory().setItem(slot, stack(data));
	}

	private static ItemStack stack(byte[] data) {
		return ItemStack.OPTIONAL_STREAM_CODEC.decode(new RegistryFriendlyByteBuf(Unpooled.wrappedBuffer(data), mc.level.registryAccess()));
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
		if (mc.level != null || mc.getConnection() != null) mc.disconnect(new PageScreen(editor), false);
		if (channel != null) channel.close();
	}

	private static String look = "";

	@Override
	protected void look(String name) {
		if (name.isEmpty() && look.isEmpty()) return;
		look = name;
		Api.look(name);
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
		RewindPlatform.clearChat();
	}

	// ---- screens ----

	@Override
	protected void showScreen(String kind) {
		LocalPlayer p = mc.player;
		Screen s = null;
		if (kind.equals("inventory")) s = new InventoryScreen(p);
		else if (kind.equals("creative")) s = new CreativeModeInventoryScreen(p, p.connection.enabledFeatures(), mc.options.operatorItemsTab().get());
		else if (kind.equals("container")) s = offered;
		else if (kind.equals("pause")) s = new PauseScreen(true);
		else if (kind.startsWith("chat:")) s = Api.chat(kind.substring(5));
		if (!kind.equals("container")) offered = null;
		shown = s;
		p.containerMenu = s instanceof AbstractContainerScreen<?> c ? c.getMenu() : p.inventoryMenu;
		if (s == null) p.inventoryMenu.setCarried(ItemStack.EMPTY);
		else Api.open(s, mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
	}

	@Override
	protected void menuItem(int slot, byte[] data) {
		if (!(shown instanceof AbstractContainerScreen<?> s)) return;
		ItemStack stack = stack(data);
		if (slot < 0) s.getMenu().setCarried(stack);
		else if (slot < s.getMenu().slots.size()) s.getMenu().getSlot(slot).set(stack);
	}

	@Override
	protected boolean drawScreen(Gfx g, int mouseX, int mouseY) {
		if (shown == null) return false;
		if (shown.width != g.width() || shown.height != g.height()) Api.resize(shown, g.width(), g.height());
		((GfxImpl) g).screen(shown, mouseX, mouseY);
		return true;
	}

	// ---- the player ----

	@Override
	protected void applySample() {
		LocalPlayer p = mc.player;
		if (p == null || cur == null) return;
		if (Api.slot(p.getInventory()) != cur.slot && cur.slot < 9) Api.slot(p.getInventory(), cur.slot);
		moveVehicle();
		if (seeking()) placeSelf(p);
	}

	private void moveVehicle() {
		if (cur == null || !cur.has(Sample.VEHICLE) || mc.level == null) return;
		Entity v = mc.level.getEntity(cur.vehicle);
		if (v == null) return;
		v.setPos(cur.vx, cur.vy, cur.vz);
		v.setYRot(cur.vyaw);
		v.setXRot(cur.vpitch);
	}

	private void placeSelf(LocalPlayer p) {
		Sample s = cur;
		p.setPos(s.x, s.y, s.z);
		p.setYRot(s.yaw);
		p.setXRot(s.pitch);
		p.setYHeadRot(s.head);
		p.setYBodyRot(s.body);
		p.setOldPosAndRot();
	}

	// ---- hooks ----

	/** End of a game tick while a replay is open. */
	public void endTick() {
		RewindPlatform.clearToasts();
		moveVehicle();
	}

	/** Runs before the replayed player's own tick: gives it the recorded movement and actions. */
	public void beforePlayerTick(LocalPlayer p) {
		if (cur == null) return;
		Api.keys(p, cur.flags);
		p.getAbilities().flying = cur.has(Sample.FLYING);
		p.setYRot(cur.yaw);
		p.setXRot(cur.pitch);
		Vec3 d = new Vec3(cur.x - p.getX(), cur.y - p.getY(), cur.z - p.getZ());
		if (d.lengthSqr() > 100) {
			p.setPos(cur.x, cur.y, cur.z);
			p.setOldPosAndRot();
			d = Vec3.ZERO;
		}
		// letting the game move the player keeps footsteps and view bobbing
		p.setDeltaMovement(cur.has(Sample.GROUND) ? d.add(0, -0.08, 0) : d);
		if (cur.has(Sample.SWING) && !settling()) RewindPlatform.startSwing(p, cur.has(Sample.SWING_OFFHAND) ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
		if (cur.has(Sample.ATTACK)) p.resetAttackStrengthTicker();
		boolean use = cur.has(Sample.USING);
		if (use && !p.isUsingItem()) p.startUsingItem(cur.has(Sample.USING_OFFHAND) ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
		else if (!use && p.isUsingItem()) p.stopUsingItem();
	}

	public void afterPlayerTick(LocalPlayer p) {
		if (cur == null) return;
		if (!p.isPassenger()) p.setPos(cur.x, cur.y, cur.z);
		p.setYRot(cur.yaw);
		p.setXRot(cur.pitch);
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
		return mc.options.fov().get();
	}

	@Override
	protected void view(int perspective, float yaw, float pitch) {
		mc.options.setCameraType(CameraType.values()[perspective]);
		LocalPlayer p = mc.player;
		p.setYRot(yaw);
		p.yRotO = yaw;
		p.setXRot(pitch);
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
