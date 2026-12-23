package com.epicstudios.epiclauncher.legacy;

import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.client.rewind.Recording;
import com.epicstudios.epiclauncher.client.rewind.Sample;
import com.epicstudios.epiclauncher.client.rewind.Session;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import io.netty.channel.ChannelPipeline;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.ControllablePlayerEntity;
import net.minecraft.inventory.slot.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.network.ClientConnection;
import net.minecraft.network.NetworkState;
import net.minecraft.network.Packet;
import net.minecraft.network.packet.s2c.play.CustomPayloadS2CPacket;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.util.PacketByteBuf;

/** Records what the server sends and what the player does, in Minecraft 1.7.10. */
public final class LegacyRecorder extends Session {
	private static final String NAME = "epic_rewind";
	private static final int[] SLOTS = Old.SLOTS;

	private final ClientConnection connection;
	private final ItemStack[] seen = new ItemStack[SLOTS.length];
	private Object seenPlayer;
	private int lastSwing;

	private LegacyRecorder(ClientConnection connection, Recording.Meta meta) throws IOException {
		super(meta);
		this.connection = connection;
	}

	/** Sits just before Minecraft's packet decoder. In singleplayer there is none, because packets arrive as they are. */
	public static void listen(ClientConnection connection, ChannelPipeline p) {
		if (p.get(NAME) != null) p.remove(NAME);
		p.addBefore(p.get("decoder") != null ? "decoder" : "packet_handler", NAME, new Tap(connection));
	}

	private static final class Tap extends ChannelInboundHandlerAdapter {
		private final ClientConnection connection;
		private LegacyRecorder recorder;
		private boolean decided;

		Tap(ClientConnection connection) { this.connection = connection; }

		@Override
		public void channelRead(ChannelHandlerContext ctx, Object msg) throws Exception {
			if (!decided && ctx.channel().attr(ClientConnection.ATTR_KEY_PROTOCOL).get() == NetworkState.PLAY) {
				// logged in: everything from here on is needed to play the session back
				decided = true;
				if (Modules.REWIND.enabled()) recorder = start(connection);
			}
			LegacyRecorder r = recorder;
			if (r != null && !r.closed()) {
				if (msg instanceof ByteBuf) r.copy((ByteBuf) msg);
				// writing a custom payload would use it up; replays leave those out anyway
				else if (msg instanceof Packet && !(msg instanceof CustomPayloadS2CPacket)) r.write((Packet) msg);
			}
			super.channelRead(ctx, msg);
		}

		@Override
		public void channelInactive(ChannelHandlerContext ctx) throws Exception {
			if (recorder != null) recorder.close();
			super.channelInactive(ctx);
		}
	}

	private void copy(ByteBuf buf) {
		byte[] e = packetEntry(buf.readableBytes());
		buf.getBytes(buf.readerIndex(), e, PACKET_START, e.length - PACKET_START);
		packet(e);
	}

	private void write(Packet p) {
		PacketByteBuf b = new PacketByteBuf(Unpooled.buffer());
		try {
			Integer id = (Integer) NetworkState.PLAY.getServerToClient().inverse().get(p.getClass());
			if (id == null) return;
			b.writeVarInt(id);
			p.write(b);
			copy(b);
		} catch (Exception e) {
			LegacyMod.LOG.warn("Epic Rewind could not record a packet", e);
		} finally {
			b.release();
		}
	}

	private static LegacyRecorder start(ClientConnection connection) {
		try {
			MinecraftClient mc = MinecraftClient.getInstance();
			Recording.Meta m = new Recording.Meta();
			m.player = mc.getSession().getUsername();
			UUID id = mc.getSession().getProfile().getId();
			m.uuid = (id != null ? id : UUID.nameUUIDFromBytes(("OfflinePlayer:" + m.player).getBytes(StandardCharsets.UTF_8))).toString();
			ServerInfo server = mc.getCurrentServerEntry();
			m.world = mc.getServer() != null ? mc.getServer().getLevelName()
				: server == null ? "Server" : server.name == null || server.name.trim().isEmpty() ? server.address : server.name;
			return new LegacyRecorder(connection, m);
		} catch (IOException e) {
			LegacyMod.LOG.warn("Epic Rewind could not start a recording", e);
		} catch (RuntimeException e) {
			LegacyMod.LOG.warn("Epic Rewind could not start a recording", e);
		}
		return null;
	}

	/** Called at the end of every client tick. */
	static void tick(MinecraftClient mc) {
		Session s = active();
		ControllablePlayerEntity p = mc.field_3805;
		if (!(s instanceof LegacyRecorder) || p == null || mc.world == null || p.field_1667.getClientConnection() != ((LegacyRecorder) s).connection) return;
		try {
			((LegacyRecorder) s).sample(p);
		} catch (IOException e) {
			LegacyMod.LOG.warn("Epic Rewind stopped recording", e);
			s.close();
		} catch (RuntimeException e) {
			LegacyMod.LOG.warn("Epic Rewind stopped recording", e);
			s.close();
		}
	}

	private Object menu;
	private final List<ItemStack> menuSeen = new ArrayList<ItemStack>();

	@Override
	protected void menuItems(Object screen) throws IOException {
		if (!(screen instanceof HandledScreen)) return;
		ScreenHandler m = ((HandledScreen) screen).screenHandler;
		if (m != menu) menuSeen.clear();
		menu = m;
		for (int i = -1; i < m.slots.size(); i++) {
			ItemStack now = i < 0 ? MinecraftClient.getInstance().field_3805.inventory.getCursorStack() : ((Slot) m.slots.get(i)).getStack();
			if (menuSeen.size() == i + 1) menuSeen.add(null);
			else if (ItemStack.equalsAll(menuSeen.get(i + 1), now)) continue;
			menuSeen.set(i + 1, now == null ? null : Old.copy(now));
			menuItem(i, bytes(now));
		}
	}

	private static byte[] bytes(ItemStack s) {
		PacketByteBuf buf = new PacketByteBuf(Unpooled.buffer());
		buf.writeItemStack(s);
		byte[] b = new byte[buf.readableBytes()];
		buf.readBytes(b);
		buf.release();
		return b;
	}

	private void sample(ControllablePlayerEntity p) throws IOException {
		boolean all = seenPlayer != p;
		seenPlayer = p;
		if (all) Arrays.fill(seen, null);
		for (int i = 0; i < SLOTS.length; i++) {
			ItemStack now = p.inventory.getInvStack(SLOTS[i]);
			if (!all && ItemStack.equalsAll(seen[i], now)) continue;
			seen[i] = Old.copy(now);
			item(SLOTS[i], bytes(now));
		}
		Sample s = new Sample();
		float fw = p.input.movementForward, side = p.input.movementSideways;
		int f = (fw > 0 ? 1 : 0) | (fw < 0 ? 2 : 0) | (side > 0 ? 4 : 0) | (side < 0 ? 8 : 0) | (p.input.jumping ? 16 : 0) | (p.input.sneaking ? 32 : 0);
		if (p.isSprinting()) f |= Sample.SPRINT;
		if (p.onGround) f |= Sample.GROUND;
		if (p.abilities.flying) f |= Sample.FLYING;
		if (Old.using(p)) f |= Sample.USING;
		int swing = p.handSwinging ? p.handSwingTicks + 2 : 0;
		if (swing > 0 && (lastSwing == 0 || swing < lastSwing)) f |= Sample.SWING;
		lastSwing = swing;
		s.x = p.x;
		s.y = p.y;
		s.z = p.z;
		s.yaw = p.yaw;
		s.pitch = p.pitch;
		s.head = p.headYaw;
		s.body = p.bodyYaw;
		s.slot = p.inventory.selectedSlot;
		Entity v = Old.vehicle(p);
		if (v != null) {
			f |= Sample.VEHICLE;
			s.vehicle = v.getEntityId();
			s.vx = v.x;
			s.vy = v.y;
			s.vz = v.z;
			s.vyaw = v.yaw;
			s.vpitch = v.pitch;
		}
		s.flags = f;
		sample(s);
	}
}
