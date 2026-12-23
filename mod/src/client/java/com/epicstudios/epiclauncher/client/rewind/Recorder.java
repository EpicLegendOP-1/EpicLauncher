package com.epicstudios.epiclauncher.client.rewind;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.AbstractContainerMenu;
import java.util.ArrayList;
import java.util.List;
import com.epicstudios.epiclauncher.EpicLauncherMod;
import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.platform.Api;
import com.epicstudios.epiclauncher.platform.RewindPlatform;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import java.io.IOException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.Connection;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.common.ClientCommonPacketListener;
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
				if (r != null && !r.closed()) {
					byte[] e = packetEntry(buf.readableBytes());
					buf.getBytes(buf.readerIndex(), e, PACKET_START, e.length - PACKET_START);
					r.packet(e);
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
			m.player = mc.getUser().getName();
			m.uuid = mc.getUser().getProfileId().toString();
			var server = mc.getCurrentServer();
			var local = mc.getSingleplayerServer();
			m.world = local != null ? local.getWorldData().getLevelName() : server != null ? server.name.isBlank() ? server.ip : server.name : "Server";
			return new Recorder(connection, m);
		} catch (IOException | RuntimeException e) {
			EpicLauncherMod.LOG.warn("Epic Rewind could not start a recording", e);
			return null;
		}
	}

	// ---- game thread ----

	/** Called at the end of every client tick. */
	static void tick(Minecraft mc) {
		if (!(active() instanceof Recorder r)) return;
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
			item(SLOTS[i], bytes(now));
		}
		Sample s = new Sample();
		int f = Api.keys(p);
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
		s.slot = Api.slot(inv);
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
		sample(s);
	}

	// what the open container holds, to save only changes
	private AbstractContainerMenu menu;
	private final List<ItemStack> menuSeen = new ArrayList<>();

	@Override
	protected void menuItems(Object screen) throws IOException {
		if (!(screen instanceof AbstractContainerScreen<?> s)) return;
		AbstractContainerMenu m = s.getMenu();
		if (m != menu) menuSeen.clear();
		menu = m;
		for (int i = -1; i < m.slots.size(); i++) {
			ItemStack now = i < 0 ? m.getCarried() : m.slots.get(i).getItem();
			if (menuSeen.size() == i + 1) menuSeen.add(ItemStack.EMPTY);
			else if (ItemStack.matches(menuSeen.get(i + 1), now)) continue;
			menuSeen.set(i + 1, now.copy());
			menuItem(i, bytes(now));
		}
	}

	private static byte[] bytes(ItemStack stack) {
		RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), Minecraft.getInstance().level.registryAccess());
		ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, stack);
		byte[] b = new byte[buf.readableBytes()];
		buf.readBytes(b);
		return b;
	}

	/** Effects the player causes (like breaking a block) are only known on this side. */
	public static void localEvent(int type, BlockPos pos, int data) {
		Session s = active();
		if (s != null) s.event(type, pos.asLong(), data);
	}
}
