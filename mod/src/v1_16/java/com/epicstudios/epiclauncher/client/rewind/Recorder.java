package com.epicstudios.epiclauncher.client.rewind;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.AbstractContainerMenu;
import java.util.ArrayList;
import java.util.List;
import com.epicstudios.epiclauncher.lite.mc.LiteMod;
import com.epicstudios.epiclauncher.client.Modules;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import io.netty.channel.ChannelPipeline;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.Connection;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.player.Input;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundCustomPayloadPacket;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;

/**
 * Records the game by keeping a copy of what the server sends, plus the player's own movement once
 * per tick.
 */
public final class Recorder extends Session {
	/** Slots of the player inventory that can be seen: hotbar, armor and offhand. */
	static final int[] SLOTS = {0, 1, 2, 3, 4, 5, 6, 7, 8, 36, 37, 38, 39, 40};
	private final Connection connection;
	// only used on the game thread
	private final ItemStack[] seen = new ItemStack[SLOTS.length];
	private Object seenPlayer;
	private float lastSwing;
	private float lastStrength = 1;

	private Recorder(Connection connection, Recording.Meta meta) throws IOException {
		super(meta);
		this.connection = connection;
	}

	private static final String NAME = "epic_rewind";

	/** Sits just before Minecraft's packet decoder. In singleplayer there is none, because packets arrive as they are. */
	public static void listen(Connection connection, ChannelPipeline p) {
		if (p.get(NAME) != null) p.remove(NAME);
		p.addBefore(p.get("decoder") != null ? "decoder" : "packet_handler", NAME, new Tap(connection));
	}

	private static final class Tap extends ChannelInboundHandlerAdapter {
		private final Connection connection;
		private Recorder recorder;
		private boolean decided;

		Tap(Connection connection) {
			this.connection = connection;
		}

		@Override
		public void channelRead(ChannelHandlerContext ctx, Object msg) throws Exception {
			if (!decided && ctx.channel().attr(Connection.ATTRIBUTE_PROTOCOL).get() == ConnectionProtocol.PLAY) {
				// logged in: everything from here on is needed to play the session back
				decided = true;
				if (Modules.REWIND.enabled()) recorder = start(connection);
			}
			Recorder r = recorder;
			if (r != null && !r.closed()) {
				if (msg instanceof ByteBuf) r.copy((ByteBuf) msg);
				// writing a custom payload would use it up; replays leave those out anyway
				else if (msg instanceof Packet && !(msg instanceof ClientboundCustomPayloadPacket)) r.write((Packet<?>) msg);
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

	private void write(Packet<?> p) {
		FriendlyByteBuf b = new FriendlyByteBuf(Unpooled.buffer());
		try {
			Integer id = ConnectionProtocol.PLAY.getPacketId(PacketFlow.CLIENTBOUND, p);
			if (id == null) return;
			b.writeVarInt(id);
			p.write(b);
			copy(b);
		} catch (IOException | RuntimeException e) {
			LiteMod.LOG.warn("Epic Rewind could not record a packet", e);
		} finally {
			b.release();
		}
	}

	private static Recorder start(Connection connection) {
		try {
			Minecraft mc = Minecraft.getInstance();
			Recording.Meta m = new Recording.Meta();
			m.player = mc.getUser().getName();
			UUID id = mc.getUser().getGameProfile().getId();
			m.uuid = (id != null ? id : UUID.nameUUIDFromBytes(("OfflinePlayer:" + m.player).getBytes(StandardCharsets.UTF_8))).toString();
			ServerData server = mc.getCurrentServer();
			IntegratedServer local = mc.getSingleplayerServer();
			m.world = local != null ? local.getWorldData().getLevelName() : server != null ? server.name.trim().isEmpty() ? server.ip : server.name : "Server";
			return new Recorder(connection, m);
		} catch (IOException | RuntimeException e) {
			LiteMod.LOG.warn("Epic Rewind could not start a recording", e);
			return null;
		}
	}

	// ---- game thread ----

	/** Called at the end of every client tick. */
	static void tick(Minecraft mc) {
		Session s = active();
		LocalPlayer p = mc.player;
		if (!(s instanceof Recorder) || p == null || mc.level == null || p.connection.getConnection() != ((Recorder) s).connection) return;
		try {
			((Recorder) s).sample(mc, p);
		} catch (IOException | RuntimeException e) {
			LiteMod.LOG.warn("Epic Rewind stopped recording", e);
			s.close();
		}
	}

	private void sample(Minecraft mc, LocalPlayer p) throws IOException {
		if (seenPlayer != p) {
			seenPlayer = p;
			java.util.Arrays.fill(seen, null);
		}
		Inventory inv = p.inventory;
		for (int i = 0; i < SLOTS.length; i++) {
			ItemStack now = inv.getItem(SLOTS[i]);
			if (seen[i] != null && ItemStack.matches(seen[i], now)) continue;
			seen[i] = now.copy();
			item(SLOTS[i], bytes(now));
		}
		Sample s = new Sample();
		Input k = p.input;
		int f = (k.up ? 1 : 0) | (k.down ? 2 : 0) | (k.left ? 4 : 0) | (k.right ? 8 : 0) | (k.jumping ? 16 : 0) | (k.shiftKeyDown ? 32 : 0);
		if (p.isSprinting()) f |= Sample.SPRINT;
		if (p.isOnGround()) f |= Sample.GROUND;
		if (p.abilities.flying) f |= Sample.FLYING;
		if (p.isUsingItem()) f |= Sample.USING | (p.getUsedItemHand() == InteractionHand.OFF_HAND ? Sample.USING_OFFHAND : 0);
		float swing = p.swinging ? p.getAttackAnim(1) + 0.01f : 0;
		if (swing > 0 && (lastSwing == 0 || swing < lastSwing)) f |= Sample.SWING | (p.swingingArm == InteractionHand.OFF_HAND ? Sample.SWING_OFFHAND : 0);
		lastSwing = swing;
		float strength = p.getAttackStrengthScale(0);
		if (strength < lastStrength) f |= Sample.ATTACK;
		lastStrength = strength;
		s.x = p.getX();
		s.y = p.getY();
		s.z = p.getZ();
		s.yaw = p.yRot;
		s.pitch = p.xRot;
		s.head = p.getYHeadRot();
		s.body = p.yBodyRot;
		s.slot = inv.selected;
		s.pose = p.getPose().ordinal();
		Entity v = p.getVehicle();
		if (v != null && v.getControllingPassenger() == p) {
			f |= Sample.VEHICLE;
			s.vehicle = v.getId();
			s.vx = v.getX();
			s.vy = v.getY();
			s.vz = v.getZ();
			s.vyaw = v.yRot;
			s.vpitch = v.xRot;
		}
		s.flags = f;
		sample(s);
	}

	// what the open container holds, to save only changes
	private AbstractContainerMenu menu;
	private final List<ItemStack> menuSeen = new ArrayList<>();

	@Override
	protected void menuItems(Object screen) throws IOException {
		if (!(screen instanceof AbstractContainerScreen)) return;
		AbstractContainerMenu m = ((AbstractContainerScreen<?>) screen).getMenu();
		if (m != menu) menuSeen.clear();
		menu = m;
		for (int i = -1; i < m.slots.size(); i++) {
			ItemStack now = i < 0 ? Minecraft.getInstance().player.inventory.getCarried() : m.slots.get(i).getItem();
			if (menuSeen.size() == i + 1) menuSeen.add(ItemStack.EMPTY);
			else if (ItemStack.matches(menuSeen.get(i + 1), now)) continue;
			menuSeen.set(i + 1, now.copy());
			menuItem(i, bytes(now));
		}
	}

	private static byte[] bytes(ItemStack stack) {
		FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
		buf.writeItem(stack);
		byte[] b = new byte[buf.readableBytes()];
		buf.readBytes(b);
		buf.release();
		return b;
	}

	/** Effects the player causes (like breaking a block) are only known on this side. */
	public static void localEvent(int type, BlockPos pos, int data) {
		Session s = active();
		if (s != null) s.event(type, pos.asLong(), data);
	}
}
