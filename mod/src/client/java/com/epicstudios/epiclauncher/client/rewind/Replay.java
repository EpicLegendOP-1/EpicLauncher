package com.epicstudios.epiclauncher.client.rewind;

import com.epicstudios.epiclauncher.EpicLauncherMod;
import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.platform.Platform;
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
import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.zip.GZIPInputStream;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientConfigurationPacketListenerImpl;
import net.minecraft.client.player.ClientInput;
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
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Plays a recording back inside the real game: the saved packets go through Minecraft's own network
 * code, so the world, players and effects look exactly like they did, and the camera can go anywhere.
 */
public final class Replay {
	private static final Minecraft mc = Minecraft.getInstance();
	/** Would open screens, talk to the server or show toasts. */
	private static final Set<String> IGNORED = Set.of("open_screen", "container_close", "open_book", "open_sign_editor", "mount_screen_open",
		"horse_screen_open", "player_combat_kill", "disconnect", "show_dialog", "clear_dialog", "resource_pack_push", "resource_pack_pop", "transfer",
		"store_cookie", "cookie_request", "select_advancements_tab", "place_ghost_recipe", "code_of_conduct", "recipe_book_add");
	/** Short-lived effects that would pile up while jumping through the recording. */
	private static final Set<String> MOMENTARY = Set.of("level_particles", "sound", "sound_entity", "stop_sound", "level_event", "explode", "update_advancements", "block_destruction");

	private static Replay active;

	public final Recording recording;
	public final Project project;
	private final EditorScreen editor;
	private final CameraType oldCamera;

	private DataInputStream in;
	private Connection connection;
	private EmbeddedChannel channel;
	private boolean inWorld, ended, closing;
	private final Set<String> warned = new HashSet<>();

	/** The last tick that was applied, and the two newest samples around the current moment. */
	private int tick = -1;
	private Sample prev, cur;
	private int seekTo = -1;
	private float seekPartial;
	private int settle;
	private float partial;
	private long lastFrame = System.nanoTime();

	boolean paused = true;
	float speed = 1;
	/** The camera the player controls; keyframes are made from it. */
	final Project.Pose manual = new Project.Pose();
	/** True: the camera follows the keyframes. */
	boolean director;
	private float chaseYaw, chasePitch;
	private double chaseTime = Double.NaN;

	private Replay(Recording recording, EditorScreen editor) {
		this.recording = recording;
		this.editor = editor;
		this.project = Project.load(recording);
		this.oldCamera = mc.options.getCameraType();
		manual.fov = mc.options.fov().get();
	}

	/** The replay that is open in the editor, or null in normal play. */
	public static Replay active() {
		return active;
	}

	static Replay open(Recording r, EditorScreen editor) throws IOException {
		Replay replay = new Replay(r, editor);
		active = replay;
		try {
			replay.connect();
		} catch (IOException | RuntimeException e) {
			replay.close();
			throw e;
		}
		replay.director = !replay.project.keys.isEmpty();
		Platform.hitboxes(false);
		Platform.actionBar("");
		replay.seek(replay.project.in);
		return replay;
	}

	// ---- connection ----

	private void connect() throws IOException {
		in = new DataInputStream(new BufferedInputStream(new GZIPInputStream(Files.newInputStream(recording.data()), 1 << 16), 1 << 16));
		inWorld = ended = false;
		tick = -1;
		prev = cur = null;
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
			new ClientConfigurationPacketListenerImpl(mc, connection, RewindPlatform.cookie(profile, editor)));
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
		if (IGNORED.contains(id) || seeking() && MOMENTARY.contains(id) || inWorld && id.equals("custom_payload")) return;
		if (packet instanceof ClientboundGameEventPacket e && e.getEvent() == ClientboundGameEventPacket.WIN_GAME) return;
		try {
			((Packet<PacketListener>) packet).handle(connection.getPacketListener());
		} catch (RuntimeException e) {
			warn(id, e);
		}
	}

	private void warn(String what, Throwable e) {
		if (warned.add(what)) EpicLauncherMod.LOG.warn("Epic Rewind: \"{}\" could not be replayed", what, e);
	}

	void close() {
		if (closing) return;
		closing = true;
		project.save(recording);
		mc.options.setCameraType(oldCamera);
		closeStream();
		if (mc.level != null || mc.getConnection() != null) mc.disconnect(editor, false);
		if (channel != null) channel.close();
		active = null;
		if (Modules.HITBOXES.enabled()) Modules.HITBOXES.onEnable();
	}

	private void closeStream() {
		try {
			if (in != null) in.close();
		} catch (IOException e) {
			// only reading, nothing is lost
		}
	}

	// ---- reading ----

	/** Reads up to and including the next tick. Returns false at the end of the recording. */
	private boolean readTick() {
		if (ended) return false;
		try {
			while (true) {
				int type = in.read();
				switch (type) {
					case -1 -> {
						return end();
					}
					case Recorder.PACKET -> {
						byte[] b = new byte[in.readInt()];
						in.readFully(b);
						if (channel.isOpen()) channel.writeInbound((Object) Unpooled.wrappedBuffer(b));
						if (!inWorld && mc.level != null && mc.player != null) inWorld = true;
					}
					case Recorder.TICK -> {
						prev = cur;
						cur = Sample.read(in);
						if (prev == null) prev = cur;
						tick++;
						applySample();
						return true;
					}
					case Recorder.ITEM -> {
						int slot = in.readUnsignedByte();
						byte[] b = new byte[in.readInt()];
						in.readFully(b);
						if (mc.player == null) break;
						ItemStack stack = ItemStack.OPTIONAL_STREAM_CODEC.decode(new RegistryFriendlyByteBuf(Unpooled.wrappedBuffer(b), mc.level.registryAccess()));
						mc.player.getInventory().setItem(slot, stack);
					}
					case Recorder.EVENT -> {
						int event = in.readInt();
						BlockPos pos = BlockPos.of(in.readLong());
						int data = in.readInt();
						if (!seeking() && mc.level != null) mc.level.levelEvent(null, event, pos, data);
					}
					default -> {
						return end();
					}
				}
			}
		} catch (IOException e) {
			return end(); // the last seconds can be cut off when the game crashed
		} catch (RuntimeException e) {
			warn("tick", e);
			return end();
		}
	}

	private boolean end() {
		ended = true;
		if (tick + 1 < recording.meta.ticks) {
			recording.meta.ticks = tick + 1;
			project.out = Math.min(project.out, tick + 1);
			project.in = Math.min(project.in, tick);
		}
		return false;
	}

	private void applySample() {
		LocalPlayer p = mc.player;
		if (p == null || cur == null) return;
		if (p.getInventory().getSelectedSlot() != cur.slot && cur.slot < 9) p.getInventory().setSelectedSlot(cur.slot);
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

	private static void placeSelf(LocalPlayer p) {
		Sample s = active.cur;
		p.setPos(s.x, s.y, s.z);
		p.setYRot(s.yaw);
		p.setXRot(s.pitch);
		p.setYHeadRot(s.head);
		p.setYBodyRot(s.body);
		p.setOldPosAndRot();
	}

	// ---- hooks ----

	/** Start of a game tick while a replay is open. */
	public void beginTick() {
		if (seeking() || settle > 0 || channel == null) return;
		readTick();
	}

	public void endTick() {
		RewindPlatform.clearToasts();
		moveVehicle();
	}

	/** Runs before the replayed player's own tick: gives it the recorded movement and actions. */
	public void beforePlayerTick(LocalPlayer p) {
		if (cur == null) return;
		if (p.input.getClass() != ClientInput.class) p.input = new ClientInput();
		int f = cur.flags;
		p.input.keyPresses = new Input((f & 1) != 0, (f & 2) != 0, (f & 4) != 0, (f & 8) != 0, (f & 16) != 0, (f & 32) != 0, (f & 64) != 0);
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
		if (cur.has(Sample.SWING) && settle == 0) RewindPlatform.startSwing(p, cur.has(Sample.SWING_OFFHAND) ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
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

	/** Called once per frame in place of the normal clock. Returns how many ticks to run. */
	public int frame(ReplayTimer timer) {
		long now = System.nanoTime();
		float dt = Math.min(0.25f, (now - lastFrame) / 1e9f);
		lastFrame = now;
		if (Exporter.running() != null) return 0; // the exporter moves the clock itself
		editor.keepOpen();
		if (seeking()) {
			long until = now + 60_000_000;
			while (tick < seekTo && System.nanoTime() < until) if (!readTick()) break;
			if (tick >= seekTo || ended) {
				partial = ended ? 0 : seekPartial;
				seekTo = -1;
				settle = 8;
			}
			timer.epic$partial(0);
			return 0;
		}
		if (settle > 0 && mc.level != null) {
			// a few ticks without new data let every entity glide to where it belongs
			for (; settle > 0; settle--) mc.tick();
			RewindPlatform.clearChat();
			chaseTime = Double.NaN;
			timer.epic$partial(partial);
		}
		float step = paused || ended ? 0 : dt * 20 * speedNow();
		if (position() + step >= project.out && position() <= project.out && step > 0) {
			paused = true;
			step = (float) Math.max(0, Math.min(0.999, project.out - position()));
		}
		return advance(timer, step);
	}

	int advance(ReplayTimer timer, float step) {
		int ticks = timer.epic$advance(step);
		partial = (partial + step) % 1;
		return ticks;
	}

	/** Called right before the world is drawn. */
	public void beforeDraw(float partial) {
		this.partial = partial;
		LocalPlayer p = mc.player;
		if (p == null || cur == null) return;
		mc.options.setCameraType(pose(partial).mode == Project.PLAYER ? CameraType.FIRST_PERSON : CameraType.THIRD_PERSON_BACK);
		// 20 samples a second would look choppy, so the view turns smoothly between them
		float yaw = Mth.rotLerp(partial, prev.yaw, cur.yaw), pitch = Mth.lerp(partial, prev.pitch, cur.pitch);
		p.setYRot(yaw);
		p.yRotO = yaw;
		p.setXRot(pitch);
		p.xRotO = pitch;
	}

	// ---- editor ----

	boolean seeking() {
		return seekTo >= 0;
	}

	/** 0 to 1 while jumping. */
	float seekProgress() {
		return seekTo <= 0 ? 1 : Math.max(0, (tick + 1f) / (seekTo + 1f));
	}

	boolean settling() {
		return settle > 0;
	}

	float speedNow() {
		return speed * (director ? project.speedAt(position()) : 1);
	}

	boolean ready() {
		return inWorld && !seeking() && cur != null;
	}

	/** Current moment in ticks. The picture shows the time between the last two ticks. */
	double position() {
		return seeking() ? seekTo + seekPartial : Math.max(0, tick) + partial;
	}

	void seek(double to) {
		to = Math.max(0, Math.min(to, recording.meta.ticks - 1));
		int t = (int) to;
		if (t == tick && !ended) {
			seekPartial = partial = (float) (to - t);
			settle = 8;
			return;
		}
		if (t < tick || ended) {
			try {
				closeStream();
				if (mc.level != null) mc.disconnect(editor, false);
				channel.close();
				connect();
			} catch (IOException e) {
				warn("seek", e);
				return;
			}
		}
		seekPartial = (float) (to - t);
		seekTo = t;
	}

	Project.Pose pose(float partial) {
		Project.Pose p = director ? project.poseAt(Math.max(0, tick) + partial) : null;
		return p == null ? manual : p;
	}

	/** Position and angles for the game's camera, or null for the player's own view. */
	public double[] camera(float partial) {
		if (cur == null || mc.player == null) return null;
		Project.Pose p = pose(partial);
		if (p.mode == Project.PLAYER) return null;
		if (p.mode == Project.FREE) return new double[] {p.x, p.y, p.z, p.yaw, p.pitch};
		Vec3 eye = eye(partial);
		float yaw = p.yaw, pitch = p.pitch;
		if (p.mode == Project.CHASE) {
			// follows the player's direction with a little delay
			double now = Math.max(0, tick) + partial;
			float ty = Mth.rotLerp(partial, prev.yaw, cur.yaw), tp = Mth.lerp(partial, prev.pitch, cur.pitch) * 0.5f;
			double dt = now - chaseTime;
			if (Double.isNaN(dt) || dt < 0 || dt > 20) {
				chaseYaw = ty;
				chasePitch = tp;
			} else {
				float k = 1 - (float) Math.exp(-dt * 0.35);
				chaseYaw = Mth.rotLerp(k, chaseYaw, ty);
				chasePitch = Mth.lerp(k, chasePitch, tp);
			}
			chaseTime = now;
			yaw = chaseYaw + p.yaw;
			pitch = Math.clamp(chasePitch + p.pitch, -89, 89);
		}
		Vec3 back = Vec3.directionFromRotation(pitch, yaw).scale(-p.dist);
		HitResult hit = mc.level.clip(new ClipContext(eye, eye.add(back), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, mc.player));
		double room = hit.getType() == HitResult.Type.MISS ? 1 : Math.max(0.1, (hit.getLocation().distanceTo(eye) - 0.25) / p.dist);
		Vec3 at = eye.add(back.scale(room));
		return new double[] {at.x, at.y, at.z, yaw, pitch};
	}

	Vec3 eye(float partial) {
		LocalPlayer p = mc.player;
		return new Vec3(Mth.lerp(partial, p.xo, p.getX()), Mth.lerp(partial, p.yo, p.getY()) + p.getEyeHeight(), Mth.lerp(partial, p.zo, p.getZ()));
	}

	public static float fov(float normal) {
		return active == null || active.cur == null ? normal : active.angle(normal);
	}

	private float angle(float normal) {
		Project.Pose p = pose(partial);
		float own = mc.options.fov().get();
		// the player's view keeps sprint and bow zoom, scaled to the chosen angle
		return p.mode == Project.PLAYER ? normal * p.fov / own : p.fov;
	}

	/** True when Minecraft's HUD should not be drawn. */
	public boolean hidesHud() {
		return !project.hud || pose(partial).mode != Project.PLAYER;
	}

	/** Screens the replayed packets try to open are ignored. */
	public boolean blocksScreen(Object screen) {
		return !closing && !(screen instanceof EditorScreen);
	}
}
