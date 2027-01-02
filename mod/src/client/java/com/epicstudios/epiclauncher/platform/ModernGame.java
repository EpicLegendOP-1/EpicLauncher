package com.epicstudios.epiclauncher.platform;

import com.epicstudios.epiclauncher.EpicLauncherMod;
import com.epicstudios.epiclauncher.client.EpicClient;
import com.epicstudios.epiclauncher.client.Game;
import com.epicstudios.epiclauncher.client.Key;
import com.epicstudios.epiclauncher.client.Waypoints;
import com.epicstudios.epiclauncher.client.Page;
import com.epicstudios.epiclauncher.client.mods.HudMods;
import com.epicstudios.epiclauncher.client.rewind.Playback;
import com.epicstudios.epiclauncher.client.rewind.Seen;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.loader.api.FabricLoader;
import com.epicstudios.epiclauncher.client.mixin.ParticleAccessor;
import com.epicstudios.epiclauncher.client.mixin.PartsAccessor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.common.ServerboundClientInformationPacket;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.world.phys.AABB;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.SimpleAnimatedParticle;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.HttpUtil;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Game for Minecraft 1.21 and newer. */
public final class ModernGame extends Game {
	private static final Minecraft mc = Minecraft.getInstance();
	private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

	// ---- keys ----

	private static final class McKey extends Key {
		private final KeyMapping k;
		private final String title;

		McKey(KeyMapping k, String title) {
			this.k = k;
			this.title = title;
		}

		@Override public String title() { return title; }

		@Override public String label() { return k.getTranslatedKeyMessage().getString(); }

		@Override public String bound() { return k.saveString(); }

		@Override public boolean unset() { return k.isUnbound(); }

		@Override public void bind(Press p) {
			k.setKey(p == null || p.name == null ? InputConstants.UNKNOWN : InputConstants.getKey(p.name));
			KeyMapping.resetMapping();
			mc.options.save();
		}

		@Override public boolean down() { return k.isDown(); }

		@Override public boolean clicked() { return k.consumeClick(); }

		@Override public void press(boolean down) { k.setDown(down); }

		@Override public boolean held() { return RewindPlatform.held(k); }
	}

	private static int code(int key) {
		return switch (key) {
			case NONE -> InputConstants.UNKNOWN.getValue();
			case RSHIFT -> InputConstants.KEY_RSHIFT;
			case F7 -> InputConstants.KEY_F7;
			case F8 -> InputConstants.KEY_F8;
			case F9 -> InputConstants.KEY_F9;
			case LALT -> InputConstants.KEY_LALT;
			default -> InputConstants.getKey("key.keyboard." + (char) Character.toLowerCase(key)).getValue();
		};
	}

	@Override public Key key(String id, String title, int def) { return new McKey(Platform.key(id, code(def)), title); }

	private final Map<KeyMapping, Key> wrapped = new IdentityHashMap<>();

	private Key wrap(KeyMapping k) { return wrapped.computeIfAbsent(k, x -> new McKey(x, x.getName())); }

	@Override public Key forward() { return wrap(mc.options.keyUp); }

	@Override public Key back() { return wrap(mc.options.keyDown); }

	@Override public Key left() { return wrap(mc.options.keyLeft); }

	@Override public Key right() { return wrap(mc.options.keyRight); }

	@Override public Key jump() { return wrap(mc.options.keyJump); }

	@Override public Key sneak() { return wrap(mc.options.keyShift); }

	@Override public Key sprint() { return wrap(mc.options.keySprint); }

	@Override public Key attack() { return wrap(mc.options.keyAttack); }

	@Override public Key use() { return wrap(mc.options.keyUse); }

	@Override public Key.Press mouse(int button) { return new Key.Press(0, Platform.mouseKey(button).getName(), false); }

	// ---- screens ----

	@Override public void show(Object screen) { Platform.setScreen(screen instanceof Page p ? new PageScreen(p) : (Screen) screen); }

	@Override public Object screen() {
		Screen s = Platform.screen();
		return s instanceof PageScreen p ? p.page : s;
	}

	@Override public boolean chatOpen() { return Platform.screen() instanceof ChatScreen; }

	// ---- the game ----

	@Override public String version() { return Api.version(); }

	@Override public String config() { return FabricLoader.getInstance().getConfigDir().toString(); }

	@Override public void warn(String text, Throwable e) { EpicLauncherMod.LOG.warn("{}", text, e); }

	@Override public boolean inWorld() { return mc.level != null && mc.player != null; }

	@Override public boolean hudHidden() { return Platform.hudHidden(); }

	@Override public boolean windowActive() { return mc.isWindowActive(); }

	@Override public int fps() { return Seen.or(Seen.FPS, mc.getFps()); }

	@Override public int ping() {
		if (Seen.now != null) return Seen.or(Seen.PING, 0);
		if (mc.getConnection() == null || mc.player == null) return 0;
		PlayerInfo i = mc.getConnection().getPlayerInfo(mc.player.getUUID());
		return i == null ? 0 : i.getLatency();
	}

	@Override public int players() {
		return Seen.now != null ? Seen.or(Seen.PLAYERS, 0) : mc.getConnection() == null ? 0 : mc.getConnection().getOnlinePlayers().size();
	}

	@Override public UUID playerId() { return mc.player == null ? null : mc.player.getUUID(); }

	@Override public UUID playerNamed(String name) {
		PlayerInfo i = mc.getConnection() == null ? null : mc.getConnection().getPlayerInfo(name);
		return i == null ? null : Api.id(i);
	}

	@Override public Collection<UUID> playerIds() {
		return mc.getConnection() == null ? Collections.emptySet() : mc.getConnection().getOnlinePlayerIds();
	}

	@Override public double[] body(UUID player) {
		Player p = mc.level == null || mc.isPaused() ? null : mc.level.getPlayerByUUID(player);
		return p == null || p.isInvisible() || p.isSpectator() ? null : new double[] {p.getX(), p.getY(), p.getZ(), p.yBodyRot};
	}

	@Override public double floor(double x, double y, double z) {
		if (mc.level == null) return -1000;
		int bx = (int) Math.floor(x), bz = (int) Math.floor(z), from = (int) Math.floor(y + 1.25);
		BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
		for (int by = from; by >= from - 6; by--) {
			at.set(bx, by, bz);
			double top = -1;
			for (AABB b : mc.level.getBlockState(at).getCollisionShape(mc.level, at).toAabbs())
				if (x - bx >= b.minX && x - bx <= b.maxX && z - bz >= b.minZ && z - bz <= b.maxZ) top = Math.max(top, b.maxY);
			if (top >= 0) return by + top > y + 1.25 ? Double.NaN : by + top;
		}
		return -1000;
	}

	@Override public int parts(UUID player) {
		Player p = mc.level == null || player == null ? null : mc.level.getPlayerByUUID(player);
		return p == null ? -1 : p.getEntityData().get(PartsAccessor.epic$parts()) & 255;
	}

	@Override public void parts(int bits) {
		if (mc.getConnection() == null) return;
		ClientInformation i = mc.options.buildPlayerInformation();
		mc.getConnection().send(new ServerboundClientInformationPacket(bits < 0 ? i : Api.parts(i, bits)));
	}

	/** The spark of a firework: it glows, also at night. */
	@Override public void dust(double x, double y, double z, int rgb, float size) {
		Particle p = mc.particleEngine.createParticle(ParticleTypes.FIREWORK, x, y, z, 0, 0.03, 0);
		if (!(p instanceof SimpleAnimatedParticle)) return;
		((SimpleAnimatedParticle) p).setColor(rgb);
		p.scale(size * 0.9f);
		p.setLifetime(18);
		((ParticleAccessor) p).epic$physics(false);
	}

	@Override public boolean singleplayer() {
		return Playback.active() != null ? Playback.active().recording.meta.server == null : mc.getSingleplayerServer() != null;
	}

	@Override public String server() {
		if (Playback.active() != null) return Playback.active().recording.meta.server;
		ServerData d = mc.getCurrentServer();
		return d == null ? null : d.ip;
	}

	@Override public String world() {
		String s = server();
		if (s != null) return Waypoints.place(s);
		if (Playback.active() != null) return Playback.active().recording.meta.world;
		return mc.getSingleplayerServer() == null ? "world" : mc.getSingleplayerServer().getWorldData().getLevelName();
	}

	// ---- playing together ----

	@Override public int lanPort() {
		IntegratedServer s = mc.getSingleplayerServer();
		return s != null && s.isPublished() ? s.getPort() : 0;
	}

	@Override public int openLan() {
		IntegratedServer s = mc.getSingleplayerServer();
		if (s == null) return 0;
		if (!s.isPublished()) Lan.open(s, HttpUtil.getAvailablePort());
		return lanPort();
	}

	// "LAN" as in Minecraft's own list: the host decides whether a player without a Microsoft account may come in
	@Override public void join(String address, String friend) { go(address, friend, ServerData.Type.LAN); }

	@Override public void joinServer(String address, String name) { go(address, name, ServerData.Type.OTHER); }

	private void go(String address, String name, ServerData.Type type) {
		if (mc.level != null) Api.quitWorld();
		ConnectScreen.startConnecting(new TitleScreen(), mc, ServerAddress.parseString(address), new ServerData(name, address, type), false, null);
	}

	@Override public void leave(String why) {
		if (mc.getConnection() != null) mc.getConnection().getConnection().disconnect(net.minecraft.network.chat.Component.literal(why));
	}

	@Override public boolean operator(UUID player, boolean on) {
		IntegratedServer s = mc.getSingleplayerServer();
		// only this server's own check with Mojang makes the id worth anything
		if (s == null || !s.usesAuthentication() || s.getPlayerList().getPlayer(player) == null) return false;
		s.execute(() -> {
			ServerPlayer p = s.getPlayerList().getPlayer(player);
			if (p == null) return;
			Lan.operator(s.getPlayerList(), p, on);
		});
		return true;
	}

	@Override public String pack() {
		String top = "Default";
		for (Pack p : mc.getResourcePackRepository().getSelectedPacks()) if (p.getId().startsWith("file/")) top = p.getTitle().getString();
		return top;
	}

	@Override public String graphicsCard() { return RewindPlatform.graphicsCard(); }

	// ---- the player ----

	@Override public String playerName() { return mc.getUser().getName(); }

	@Override public double x() { return mc.player.getX(); }

	@Override public double y() { return mc.player.getY(); }

	@Override public double z() { return mc.player.getZ(); }

	@Override public double dx() { return mc.player.getX() - mc.player.xo; }

	@Override public double dy() { return mc.player.getY() - mc.player.yo; }

	@Override public double dz() { return mc.player.getZ() - mc.player.zo; }

	@Override public float yaw() { return mc.player.getYRot(); }

	@Override public float pitch() { return mc.player.getXRot(); }

	@Override public float cameraYaw() { return Api.yaw(Platform.camera()); }

	@Override public float health() { return mc.player.getHealth(); }

	@Override public float maxHealth() { return mc.player.getMaxHealth(); }

	@Override public float absorption() { return mc.player.getAbsorptionAmount(); }

	@Override public int food() { return mc.player.getFoodData().getFoodLevel(); }

	@Override public float saturation() { return mc.player.getFoodData().getSaturationLevel(); }

	@Override public int armor() { return mc.player.getArmorValue(); }

	@Override public int level() { return mc.player.experienceLevel; }

	@Override public float levelProgress() { return mc.player.experienceProgress; }

	@Override public int air() { return mc.player.getAirSupply(); }

	@Override public int maxAir() { return mc.player.getMaxAirSupply(); }

	@Override public boolean onGround() { return mc.player.onGround(); }

	@Override public boolean sprinting() { return mc.player.isSprinting(); }

	@Override public boolean sneaking() { return mc.player.isCrouching(); }

	@Override public boolean flying() { return mc.player.getAbilities().flying; }

	@Override public boolean gliding() { return mc.player.isFallFlying(); }

	@Override public float attackStrength() { return mc.player.getAttackStrengthScale(0); }

	@Override public int using() { return mc.player.isUsingItem() ? mc.player.getTicksUsingItem() : 0; }

	// ---- items ----

	private static ItemStack stack(Object o) { return o == null ? ItemStack.EMPTY : (ItemStack) o; }

	@Override public Object slot(int i) { return mc.player.getInventory().getItem(i); }

	@Override public Object armorItem(int i) { return mc.player.getItemBySlot(ARMOR[i]); }

	@Override public Object hand() { return mc.player.getMainHandItem(); }

	@Override public Object offhand() { return mc.player.getOffhandItem(); }

	@Override public boolean empty(Object item) { return stack(item).isEmpty(); }

	@Override public int count(Object item) { return stack(item).getCount(); }

	@Override public int maxDamage(Object item) { return stack(item).isDamageableItem() ? stack(item).getMaxDamage() : 0; }

	@Override public int damage(Object item) { return stack(item).getDamageValue(); }

	@Override public String name(Object item) { return stack(item).getHoverName().getString(); }

	@Override public String id(Object item) { return BuiltInRegistries.ITEM.getKey(stack(item).getItem()).getPath(); }

	@Override public Object item(String id) {
		Item item = Api.item(id);
		return Platform.ready(item) ? new ItemStack(item) : ItemStack.EMPTY;
	}

	@Override public float cooldown(Object item) { return Api.cooldown(stack(item)); }

	@Override public List<Effect> effects() {
		List<Effect> out = new ArrayList<>();
		for (MobEffectInstance e : mc.player.getActiveEffects()) {
			Effect x = new Effect();
			x.icon = e.getEffect();
			x.name = e.getEffect().value().getDisplayName().getString() + (e.getAmplifier() > 0 ? " " + (e.getAmplifier() + 1) : "");
			x.ticks = e.getDuration();
			x.infinite = e.isInfiniteDuration();
			out.add(x);
		}
		return out;
	}

	// ---- the world ----

	@Override public String dimension() { return Api.dimension(); }

	@Override public String biome() { 
		String id = Api.biome();
		return id == null ? "Unknown" : HudMods.title(id);
	 }

	@Override public int light(boolean sky) { return mc.level.getBrightness(sky ? LightLayer.SKY : LightLayer.BLOCK, mc.player.blockPosition()); }

	@Override public long dayTime() { return Platform.dayTime(mc.level); }

	@Override public boolean raining() { return mc.level.isRaining(); }

	@Override public boolean thundering() { return mc.level.isThundering(); }

	@Override public int entities() { return mc.level.getEntityCount(); }

	@Override public double[] spawn() {
		BlockPos p = Api.spawn();
		return new double[] {p.getX() + 0.5, p.getZ() + 0.5};
	}

	private BlockState lastBlock;
	private Target block;

	@Override public Target block() {
		if (!(mc.hitResult instanceof BlockHitResult b) || b.getType() != HitResult.Type.BLOCK) return null;
		BlockState s = mc.level.getBlockState(b.getBlockPos());
		if (s == lastBlock) return block;
		lastBlock = s;
		block = new Target();
		block.item = new ItemStack(s.getBlock());
		block.name = s.getBlock().getName().getString();
		block.detail = HudMods.title(BuiltInRegistries.BLOCK.getKey(s.getBlock()).getNamespace());
		return block;
	}

	private static Target target(Entity e) {
		Target t = new Target();
		t.name = e.getDisplayName().getString();
		t.player = e instanceof Player;
		if (e instanceof LivingEntity l) {
			t.health = l.getHealth();
			t.maxHealth = l.getMaxHealth();
		}
		return t;
	}

	@Override public Target entity() { return mc.crosshairPickEntity == null ? null : target(mc.crosshairPickEntity); }

	@Override public boolean aimingAtMob() { return mc.crosshairPickEntity instanceof LivingEntity; }

	@Override public Target mount() {
		if (!(mc.player.getVehicle() instanceof LivingEntity v)) return null;
		Target t = target(v);
		if (v.getAttribute(Attributes.MOVEMENT_SPEED) != null) t.speed = v.getAttributeValue(Attributes.MOVEMENT_SPEED) * 42.16;
		if (v.getAttribute(Attributes.JUMP_STRENGTH) != null) {
			double j = v.getAttributeValue(Attributes.JUMP_STRENGTH);
			t.jump = -0.1817584952 * j * j * j + 3.689713992 * j * j + 2.128599134 * j - 0.343930367; // height in blocks
		}
		return t;
	}

	@Override public int breaking() {
		int stage = mc.gameMode == null || !mc.gameMode.isDestroying() ? -1 : mc.gameMode.getDestroyStage();
		return stage < 0 ? -1 : stage * 10;
	}

	private static Spot spot(Entity e, double up, String text, int color) {
		Vec3 p = e.getPosition(Api.timer().getGameTimeDeltaPartialTick(true));
		Spot s = new Spot();
		s.x = p.x;
		s.y = p.y + up;
		s.z = p.z;
		s.text = text;
		s.color = color;
		return s;
	}

	@Override public List<Spot> tnt() {
		List<Spot> out = new ArrayList<>();
		for (Entity e : mc.level.entitiesForRendering()) {
			if (!(e instanceof PrimedTnt t) || t.distanceToSqr(mc.player) > 48 * 48) continue;
			float s = t.getFuse() / 20f;
			out.add(spot(e, 1.3, String.format(Locale.ROOT, "%.1f", s), s < 1 ? 0xFFEF4444 : s < 2 ? 0xFFF59E0B : 0xFF22C55E));
		}
		return out;
	}

	@Override public List<Spot> droppedItems(double within) {
		List<Spot> out = new ArrayList<>();
		for (Entity e : mc.level.entitiesForRendering()) {
			// only what the player can see anyway, never through walls
			if (!(e instanceof ItemEntity i) || i.distanceToSqr(mc.player) > within * within || !mc.player.hasLineOfSight(i)) continue;
			ItemStack s = i.getItem();
			out.add(spot(e, 0.7, s.getHoverName().getString() + (s.getCount() > 1 ? " x" + s.getCount() : ""), 0xFFFFFFFF));
			if (out.size() >= 40) break;
		}
		return out;
	}

	@Override public double[] camera() {
		Vec3 p = Api.pos(Platform.camera());
		return new double[] {p.x, p.y, p.z};
	}

	@Override public double[] aim(double x, double y, double z) {
		Camera cam = Platform.camera();
		Vec3 p = Api.pos(cam);
		double yaw = Math.toRadians(Api.yaw(cam)), pitch = Math.toRadians(Api.pitch(cam));
		double fx = -Math.sin(yaw) * Math.cos(pitch), fy = -Math.sin(pitch), fz = Math.cos(yaw) * Math.cos(pitch);
		double ahead = (x - p.x) * fx + (y - p.y) * fy + (z - p.z) * fz;
		if (Math.abs(ahead) < 0.001) { // Minecraft divides by it
			x += fx * 0.002;
			y += fy * 0.002;
			z += fz * 0.002;
			ahead += 0.002;
		}
		Vec3 s = Api.toScreen(new Vec3(x, y, z));
		return new double[] {s.x * ahead, s.y * ahead, ahead};
	}

	/** Asking Minecraft is slow here, because it puts its matrices together each time. So it is asked once, for the width and height of the view. */
	@Override public double[][] view(double[] at) {
		Camera cam = Platform.camera();
		Vec3 p = Api.pos(cam);
		double yaw = Math.toRadians(Api.yaw(cam)), pitch = Math.toRadians(Api.pitch(cam)), a = Math.sin(yaw), b = Math.cos(yaw), c = Math.sin(pitch), d = Math.cos(pitch);
		double[][] view = {{-b, 0, -a, 0}, {-a * c, d, b * c, 0}, {-a * d, -c, b * d, 0}};
		Vec3 s = Api.toScreen(new Vec3(p.x + view[0][0] + view[1][0] + view[2][0], p.y + view[1][1] + view[2][1], p.z + view[0][2] + view[1][2] + view[2][2]));
		for (int i = 0; i < 3; i++) {
			view[0][i] *= s.x;
			view[1][i] *= s.y;
		}
		for (double[] v : view) v[3] = v[0] * (at[0] - p.x) + v[1] * (at[1] - p.y) + v[2] * (at[2] - p.z);
		return view;
	}

	// ---- doing things ----

	private static boolean telling;

	/** Every new line in the chat. */
	public static void chat(String text) {
		if (!telling) EpicClient.chat(text);
	}

	@Override public void actionBar(String text) { Platform.actionBar(text); }

	@Override public void tell(String text) { tell(Component.literal(text)); }

	@Override public void tell(String text, String[]... links) {
		MutableComponent all = Component.literal(text);
		for (String[] l : links) all.append(Component.literal("  \u00a7d\u00a7n" + l[0]).withStyle(s -> ChatLinks.link(s, l[1], Component.literal(l[2]))));
		tell(all);
	}

	private static void tell(Component text) {
		telling = true;
		try {
			RewindPlatform.tell(text);
		} finally {
			telling = false;
		}
	}

	@Override public void say(String text) {
		if (mc.getConnection() == null) return;
		if (text.startsWith("/")) mc.getConnection().sendCommand(text.substring(1));
		else mc.getConnection().sendChat(text);
	}

	@Override public void sound(String name) {
		switch (name) {
			case "click" -> Platform.clickSound();
			case "ping" -> Platform.sound(SoundEvents.EXPERIENCE_ORB_PICKUP, 1, 0.6f);
			case "hit" -> Platform.sound(SoundEvents.ARROW_HIT_PLAYER, 1.2f, 0.35f);
			default -> Platform.sound(SoundEvents.NOTE_BLOCK_PLING.value(), 0.8f, 0.8f);
		}
	}

	@Override public void sound(String since113, String since19, String before, float volume, float pitch, double x, double y, double z) {
		GameSounds.play("minecraft:" + since113, "player", volume, pitch, x, y, z);
	}

	@Override public void copy(String text) { mc.keyboardHandler.setClipboard(text); }

	@Override public void clearChat() { RewindPlatform.clearChat(); }

	@Override public void clearToasts() { RewindPlatform.clearToasts(); }

	@Override public int perspective() { return mc.options.getCameraType().ordinal(); }

	@Override public void perspective(int p) { mc.options.setCameraType(CameraType.values()[p]); }

	@Override public void hitboxes(boolean on) { Platform.hitboxes(on); }

	@Override public void chunkBorders(boolean on) { Platform.chunkBorders(on); }

	@Override public void smoothCamera(boolean on) { mc.options.smoothCamera = on; }

	@Override public void lowEndSettings() {
		Options o = mc.options;
		int distance = o.renderDistance().get();
		Platform.lowEndGraphics();
		o.renderDistance().set(distance); // Minecraft's "Fast" preset changes it, but how far to see is the player's choice
		o.simulationDistance().set(Math.min(o.simulationDistance().get(), 6));
		o.entityDistanceScaling().set(0.5);
		o.entityShadows().set(false);
		o.mipmapLevels().set(Math.min(o.mipmapLevels().get(), 2));
		o.enableVsync().set(false);
		o.save();
	}

	@Override public int option(String name) {
		Options o = mc.options;
		return switch (name) {
			case "clouds" -> o.cloudStatus().get().ordinal();
			case "shadows" -> o.entityShadows().get() ? 1 : 0;
			case "distance" -> o.renderDistance().get();
			case "blur" -> o.menuBackgroundBlurriness().get();
			case "glint" -> (int) Math.round(o.glintStrength().get() * 100);
			case "distortion" -> (int) Math.round(o.screenEffectScale().get() * 100);
			case "darkness" -> (int) Math.round(o.darknessEffectScale().get() * 100);
			case "bobbing" -> o.bobView().get() ? 1 : 0;
			case "fps" -> o.framerateLimit().get() >= 260 ? 0 : o.framerateLimit().get();
			case "vsync" -> o.enableVsync().get() ? 1 : 0;
			case "vulkan" -> Platform.vulkan() ? 1 : 0;
			case "textures" -> Platform.smoothTextures() ? 1 : 0;
			default -> 0;
		};
	}

	@Override public void option(String name, int v) {
		Options o = mc.options;
		switch (name) {
			case "clouds" -> o.cloudStatus().set(CloudStatus.values()[v]);
			case "shadows" -> o.entityShadows().set(v != 0);
			case "distance" -> o.renderDistance().set(v);
			case "blur" -> o.menuBackgroundBlurriness().set(v);
			case "glint" -> o.glintStrength().set(v / 100.0);
			case "distortion" -> o.screenEffectScale().set(v / 100.0);
			case "darkness" -> o.darknessEffectScale().set(v / 100.0);
			case "bobbing" -> o.bobView().set(v != 0);
			case "fps" -> o.framerateLimit().set(v == 0 ? 260 : v);
			case "vsync" -> o.enableVsync().set(v != 0);
			case "vulkan" -> { if (v == 0) Platform.preferOpenGl(); }
			default -> {}
		}
	}

	@Override public void saveOptions() { mc.options.save(); }

	@Override public boolean ground() {
		int x = mc.player.blockPosition().getX() >> 4, z = mc.player.blockPosition().getZ() >> 4;
		for (int i = 0; i < 25; i++) if (mc.level.getChunkSource().getChunk(x + i % 5 - 2, z + i / 5 - 2, net.minecraft.world.level.chunk.status.ChunkStatus.FULL, false) == null) return false;
		return true;
	}

	@Override public void glint(com.epicstudios.epiclauncher.client.mods.EnchantGlint m) { Glint.update(m); }

	@Override public Object texture(String name, int w, int h, int[] argb) { return Capes.texture(name, w, h, argb); }

	@Override public void free(Object texture) { Capes.free(texture); }

	/** Only the versions that have src/up26. */
	private static final boolean UPSCALER = ModernGame.class.getResource("/epicclient.upscale.mixins.json") != null;

	/** Only the versions that have src/fast26. */
	private static final boolean FAST_HUD = ModernGame.class.getResource("/epicclient.fast.mixins.json") != null;

	@Override public boolean supports(String mod) { return mod.equals("upscaler") ? UPSCALER : !mod.equals("fasthud") || FAST_HUD; }
}
