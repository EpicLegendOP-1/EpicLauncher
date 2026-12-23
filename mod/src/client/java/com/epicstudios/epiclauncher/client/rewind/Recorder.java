package com.epicstudios.epiclauncher.client.rewind;

import com.epicstudios.epiclauncher.EpicLauncherMod;
import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.platform.RewindPlatform;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.zip.Deflater;
import java.util.zip.GZIPOutputStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.Connection;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.common.ClientCommonPacketListener;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.item.ItemStack;

/**
 * Records the game by keeping a copy of what the server sends, plus the player's own movement once
 * per tick. No picture is captured while playing, so the frame rate is not touched: the network
 * thread copies bytes, and a background thread compresses and saves them.
 */
public final class Recorder implements Rewind.Take {
	/** Slots of the player inventory that can be seen: hotbar, armor and offhand. */
	static final int[] SLOTS = {0, 1, 2, 3, 4, 5, 6, 7, 8, 36, 37, 38, 39, 40};
	private static final long MAX_BYTES = 1_500_000_000L;
	private static final byte[] END = new byte[0];

	private static volatile Recorder current;

	private final Connection connection;
	private final Recording recording;
	private final LinkedBlockingQueue<byte[]> queue = new LinkedBlockingQueue<>();
	private volatile boolean closed;
	private long written;
	// only used on the game thread
	private int ticks;
	private int clipStart = -1;
	private final ItemStack[] seen = new ItemStack[SLOTS.length];
	private Object seenPlayer;
	private float lastSwing;
	private float lastStrength = 1;
	private final ByteArrayOutputStream scratch = new ByteArrayOutputStream(128);

	private Recorder(Connection connection, Recording recording) {
		this.connection = connection;
		this.recording = recording;
		Thread t = new Thread(this::writeLoop, "Epic Rewind writer");
		t.setDaemon(true);
		t.setPriority(Thread.MIN_PRIORITY);
		t.start();
	}

	/** Sits just before Minecraft's packet decoder, so it sees plain packets in order. */
	public static final class Tap extends ChannelInboundHandlerAdapter {
		private final Connection connection;
		private Recorder recorder;
		private boolean decided;

		public Tap(Connection connection) {
			this.connection = connection;
		}

		@Override
		public void channelRead(ChannelHandlerContext ctx, Object msg) throws Exception {
			if (msg instanceof ByteBuf buf) {
				if (!decided && connection.getPacketListener() instanceof ClientCommonPacketListener) {
					// logged in: everything from here on is needed to play the session back
					decided = true;
					if (Modules.REWIND.enabled()) recorder = start(connection);
				}
				Recorder r = recorder;
				if (r != null && !r.closed) {
					int n = buf.readableBytes();
					byte[] e = new byte[n + 5];
					e[0] = Playback.PACKET;
					e[1] = (byte) (n >>> 24);
					e[2] = (byte) (n >>> 16);
					e[3] = (byte) (n >>> 8);
					e[4] = (byte) n;
					buf.getBytes(buf.readerIndex(), e, 5, n);
					r.queue.add(e);
				}
			}
			super.channelRead(ctx, msg);
		}

		@Override
		public void channelInactive(ChannelHandlerContext ctx) throws Exception {
			if (recorder != null) recorder.close();
			super.channelInactive(ctx);
		}
	}

	private static Recorder start(Connection connection) {
		try {
			Minecraft mc = Minecraft.getInstance();
			Recording.Meta m = new Recording.Meta();
			m.minecraft = Recording.gameVersion();
			m.started = System.currentTimeMillis();
			m.player = mc.getUser().getName();
			m.uuid = mc.getUser().getProfileId().toString();
			var server = mc.getCurrentServer();
			var local = mc.getSingleplayerServer();
			m.world = local != null ? local.getWorldData().getLevelName() : server != null ? server.name.isBlank() ? server.ip : server.name : "Server";
			String name = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss"));
			Path dir = Recording.root().resolve(name);
			for (int i = 2; Files.exists(dir); i++) dir = Recording.root().resolve(name + "_" + i);
			Files.createDirectories(dir);
			Recorder old = current;
			if (old != null) old.close();
			Recorder r = new Recorder(connection, new Recording(dir, m));
			r.recording.save();
			current = r;
			return r;
		} catch (IOException | RuntimeException e) {
			EpicLauncherMod.LOG.warn("Epic Rewind could not start a recording", e);
			return null;
		}
	}

	/** The recorder of the world the player is in, or null. */
	static Recorder active() {
		Recorder r = current;
		return r == null || r.closed ? null : r;
	}

	// ---- game thread ----

	/** Called at the end of every client tick. */
	static void tick(Minecraft mc) {
		Recorder r = active();
		if (r == null) return;
		LocalPlayer p = mc.player;
		if (p == null || mc.level == null || p.connection.getConnection() != r.connection) return;
		try {
			r.sample(mc, p);
		} catch (IOException | RuntimeException e) {
			EpicLauncherMod.LOG.warn("Epic Rewind stopped recording", e);
			r.close();
		}
	}

	private void sample(Minecraft mc, LocalPlayer p) throws IOException {
		if (seenPlayer != p) {
			seenPlayer = p;
			java.util.Arrays.fill(seen, null);
		}
		var inv = p.getInventory();
		for (int i = 0; i < SLOTS.length; i++) {
			ItemStack now = inv.getItem(SLOTS[i]);
			if (seen[i] != null && ItemStack.matches(seen[i], now)) continue;
			seen[i] = now.copy();
			RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), mc.level.registryAccess());
			ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, now);
			byte[] b = new byte[buf.readableBytes()];
			buf.readBytes(b);
			DataOutputStream o = entry(Playback.ITEM);
			o.writeByte(SLOTS[i]);
			o.writeInt(b.length);
			o.write(b);
			queue.add(scratch.toByteArray());
		}
		Sample s = new Sample();
		Input k = p.input.keyPresses;
		int f = (k.forward() ? 1 : 0) | (k.backward() ? 2 : 0) | (k.left() ? 4 : 0) | (k.right() ? 8 : 0) | (k.jump() ? 16 : 0) | (k.shift() ? 32 : 0) | (k.sprint() ? 64 : 0);
		if (p.isSprinting()) f |= Sample.SPRINT;
		if (p.onGround()) f |= Sample.GROUND;
		if (p.getAbilities().flying) f |= Sample.FLYING;
		if (p.isUsingItem()) f |= Sample.USING | (p.getUsedItemHand() == InteractionHand.OFF_HAND ? Sample.USING_OFFHAND : 0);
		float swing = RewindPlatform.swing(p);
		if (swing > 0 && (lastSwing == 0 || swing < lastSwing)) f |= Sample.SWING | (RewindPlatform.swingsOffhand(p) ? Sample.SWING_OFFHAND : 0);
		lastSwing = swing;
		float strength = p.getAttackStrengthScale(0);
		if (strength < lastStrength) f |= Sample.ATTACK;
		lastStrength = strength;
		s.x = p.getX();
		s.y = p.getY();
		s.z = p.getZ();
		s.yaw = p.getYRot();
		s.pitch = p.getXRot();
		s.head = p.getYHeadRot();
		s.body = p.yBodyRot;
		s.slot = inv.getSelectedSlot();
		s.pose = p.getPose().ordinal();
		Entity v = p.getVehicle();
		if (v != null && v.getControllingPassenger() == p) {
			f |= Sample.VEHICLE;
			s.vehicle = v.getId();
			s.vx = v.getX();
			s.vy = v.getY();
			s.vz = v.getZ();
			s.vyaw = v.getYRot();
			s.vpitch = v.getXRot();
		}
		s.flags = f;
		s.write(entry(Playback.TICK));
		queue.add(scratch.toByteArray());
		recording.meta.ticks = ++ticks;
	}

	private DataOutputStream entry(int type) {
		scratch.reset();
		scratch.write(type);
		return new DataOutputStream(scratch);
	}

	/** Effects the player causes (like breaking a block) are only known on this side. */
	public static void localEvent(int type, BlockPos pos, int data) {
		Recorder r = active();
		if (r == null) return;
		try {
			DataOutputStream o = r.entry(Playback.EVENT);
			o.writeInt(type);
			o.writeLong(pos.asLong());
			o.writeInt(data);
			r.queue.add(r.scratch.toByteArray());
		} catch (IOException e) {
			// writing to memory can't fail
		}
	}

	@Override
	public boolean clipping() {
		return clipStart >= 0;
	}

	@Override
	public int clipTicks() {
		return ticks - clipStart;
	}

	@Override
	public void startClip() {
		clipStart = ticks;
	}

	@Override
	public void stopClip() {
		addClip("Recording", clipStart, ticks);
		clipStart = -1;
	}

	@Override
	public int clipLast(int length) {
		int from = Math.max(0, ticks - length);
		addClip("Clip", from, ticks);
		return ticks - from;
	}

	private void addClip(String kind, int from, int to) {
		List<Recording.Clip> clips = recording.meta.clips;
		int n = 1;
		for (Recording.Clip c : clips) if (c.name.startsWith(kind)) n++;
		clips.add(new Recording.Clip(kind + " " + n, from, Math.max(from + 1, to)));
		recording.meta.pinned = true;
		queue.add(new byte[] {-1}); // the writer saves meta.json
	}

	@Override
	public void mark() {
		recording.meta.markers.add(ticks);
		queue.add(new byte[] {-1});
	}

	@Override
	public void close() {
		if (closed) return;
		closed = true;
		if (current == this) current = null;
		if (clipStart >= 0) {
			recording.meta.clips.add(new Recording.Clip("Recording " + (recording.meta.clips.size() + 1), clipStart, Math.max(clipStart + 1, ticks)));
			recording.meta.pinned = true;
			clipStart = -1;
		}
		queue.add(END);
	}

	// ---- writer thread ----

	private void writeLoop() {
		Recording.prune(Modules.REWIND.keep.get().intValue(), (long) (Modules.REWIND.disk.get() * 1_000_000_000L), recording.dir);
		try (OutputStream out = new BufferedOutputStream(new FastGzip(Files.newOutputStream(recording.data())), 1 << 16)) {
			long flushed = System.nanoTime();
			while (true) {
				byte[] e = queue.take();
				if (e == END) break;
				if (e.length == 1) {
					recording.save();
					continue;
				}
				out.write(e);
				written += e.length;
				if (written > MAX_BYTES && !closed) {
					EpicLauncherMod.LOG.info("Epic Rewind: this session reached its size limit, so recording stopped");
					closed = true;
					if (current == this) current = null;
					break;
				}
				if (System.nanoTime() - flushed > 10_000_000_000L) {
					// keeps what was played so far even if the game crashes
					out.flush();
					recording.save();
					flushed = System.nanoTime();
				}
			}
		} catch (IOException e) {
			EpicLauncherMod.LOG.warn("Epic Rewind could not write the recording (is the disk full?)", e);
			closed = true;
			if (current == this) current = null;
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
		queue.clear();
		if (recording.meta.ticks < 40 && !recording.meta.pinned) recording.delete();
		else recording.save();
		done = true;
	}

	private volatile boolean done;

	/** Waits (briefly) for the last session to reach the disk, so the list shows it. */
	static void awaitSaved(Recorder r) {
		if (r == null) return;
		for (int i = 0; i < 100 && !r.done; i++) {
			try {
				Thread.sleep(10);
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
				return;
			}
		}
	}

	private static final class FastGzip extends GZIPOutputStream {
		FastGzip(OutputStream out) throws IOException {
			super(out, 1 << 16, true);
			def.setLevel(Deflater.BEST_SPEED);
		}
	}
}
