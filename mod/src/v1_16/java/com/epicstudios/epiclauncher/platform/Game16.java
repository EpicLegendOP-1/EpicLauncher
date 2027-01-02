package com.epicstudios.epiclauncher.platform;

import com.epicstudios.epiclauncher.client.EpicClient;
import com.epicstudios.epiclauncher.client.Game;
import com.epicstudios.epiclauncher.client.Key;
import com.epicstudios.epiclauncher.client.Waypoints;
import com.epicstudios.epiclauncher.client.Page;
import com.epicstudios.epiclauncher.client.mixin.BreakAccessor;
import com.epicstudios.epiclauncher.client.mixin.GameAccessor;
import com.epicstudios.epiclauncher.client.mixin.KeyAccessor;
import com.epicstudios.epiclauncher.client.mods.HudMods;
import com.epicstudios.epiclauncher.client.rewind.Playback;
import com.epicstudios.epiclauncher.client.rewind.Seen;
import com.epicstudios.epiclauncher.lite.mc.LiteMod;
import com.mojang.blaze3d.platform.GlUtil;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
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
import net.minecraft.network.protocol.game.ServerboundClientInformationPacket;
import net.minecraft.world.phys.AABB;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.SimpleAnimatedParticle;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.GraphicsStatus;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.sounds.SoundEvent;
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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

/** Game for Minecraft 1.16. */
public final class Game16 extends Game {
	private static final Minecraft mc = Minecraft.getInstance();
	private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

	private static final String VERSION = FabricLoader.getInstance().getModContainer("minecraft").get().getMetadata().getVersion().getFriendlyString();
	/** Strength of the enchantment glint in percent; this version has no option for it. */
	public static int glint = 100;
	/** The field of view the world was last drawn with. */
	public static double fov = 70;

	public static float mouseX() { return (float) (mc.mouseHandler.xpos() * mc.getWindow().getGuiScaledWidth() / mc.getWindow().getScreenWidth()); }

	public static float mouseY() { return (float) (mc.mouseHandler.ypos() * mc.getWindow().getGuiScaledHeight() / mc.getWindow().getScreenHeight()); }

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

		@Override public boolean held() { 
			InputConstants.Key key = InputConstants.getKey(k.saveString());
			return key.getType() != InputConstants.Type.MOUSE && key != InputConstants.UNKNOWN && InputConstants.isKeyDown(mc.getWindow().getWindow(), key.getValue());
		}
	}

	private static int code(int key) {
		switch (key) {
			case NONE: return InputConstants.UNKNOWN.getValue();
			case RSHIFT: return GLFW.GLFW_KEY_RIGHT_SHIFT;
			case F7: return GLFW.GLFW_KEY_F7;
			case F8: return GLFW.GLFW_KEY_F8;
			case F9: return GLFW.GLFW_KEY_F9;
			case LALT: return GLFW.GLFW_KEY_LEFT_ALT;
			default: return InputConstants.getKey("key.keyboard." + (char) Character.toLowerCase(key)).getValue();
		}
	}

	private static final String GROUP = "Epic Client";
	/** The client's own keys; they join Minecraft's list just before it reads options.txt. */
	private static final List<KeyMapping> OWN = new ArrayList<>();

	public static KeyMapping[] withOwn(KeyMapping[] keys) {
		List<KeyMapping> all = new ArrayList<>(java.util.Arrays.asList(keys));
		for (KeyMapping k : OWN) if (!all.contains(k)) all.add(k);
		return all.toArray(new KeyMapping[0]);
	}

	@Override public Key key(String id, String title, int def) {
		KeyAccessor.epic$groups().putIfAbsent(GROUP, 100);
		KeyMapping k = new KeyMapping(title, code(def), GROUP);
		OWN.add(k);
		return new McKey(k, title);
	}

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

	@Override public Key.Press mouse(int button) { return new Key.Press(0, InputConstants.Type.MOUSE.getOrCreate(button).getName(), false); }

	// ---- screens ----

	@Override public void show(Object screen) { mc.setScreen(screen instanceof Page ? new PageScreen((Page) screen) : (Screen) screen); }

	@Override public Object screen() {
		Screen s = mc.screen;
		return s instanceof PageScreen ? ((PageScreen) s).page : s;
	}

	@Override public boolean chatOpen() { return mc.screen instanceof ChatScreen; }

	// ---- the game ----

	@Override public String version() { return VERSION; }

	@Override public String config() { return FabricLoader.getInstance().getConfigDir().toString(); }

	@Override public void warn(String text, Throwable e) { LiteMod.LOG.warn(text, e); }

	@Override public boolean inWorld() { return mc.level != null && mc.player != null; }

	@Override public boolean hudHidden() { return mc.options.hideGui || mc.options.renderDebug; }

	@Override public boolean windowActive() { return mc.isWindowActive(); }

	@Override public int fps() { return Seen.or(Seen.FPS, GameAccessor.epic$fps()); }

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
		return i == null ? null : i.getProfile().getId();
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
		if (bits < 0) mc.options.broadcastOptions();
		else mc.getConnection().send(new ServerboundClientInformationPacket(mc.options.languageCode, mc.options.renderDistance, mc.options.chatVisibility, mc.options.chatColors, bits, mc.options.mainHand));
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
		if (!s.isPublished()) s.publishServer(s.getDefaultGameType(), false, HttpUtil.getAvailablePort());
		return lanPort();
	}

	// "LAN" as in Minecraft's own list: the host decides whether a player without a Microsoft account may come in
	@Override public void join(String address, String friend) { go(address, friend, true); }

	@Override public void joinServer(String address, String name) { go(address, name, false); }

	private void go(String address, String name, boolean lan) {
		if (mc.level != null) com.epicstudios.epiclauncher.client.rewind.Rewind16.quitWorld();
		mc.setScreen(new ConnectScreen(new TitleScreen(), mc, new ServerData(name, address, lan)));
	}

	@Override public void leave(String why) {
		if (mc.getConnection() != null) mc.getConnection().getConnection().disconnect(new TextComponent(why));
	}

	@Override public boolean operator(UUID player, boolean on) {
		IntegratedServer s = mc.getSingleplayerServer();
		// only this server's own check with Mojang makes the id worth anything
		if (s == null || !s.usesAuthentication() || s.getPlayerList().getPlayer(player) == null) return false;
		s.execute(() -> {
			ServerPlayer p = s.getPlayerList().getPlayer(player);
			if (p == null) return;
			if (on) s.getPlayerList().op(p.getGameProfile());
			else s.getPlayerList().deop(p.getGameProfile());
		});
		return true;
	}

	@Override public String pack() {
		String top = "Default";
		for (Pack p : mc.getResourcePackRepository().getSelectedPacks()) if (p.getId().startsWith("file/")) top = p.getTitle().getString();
		return top;
	}

	@Override public String graphicsCard() { return GlUtil.getRenderer(); }

	// ---- the player ----

	@Override public String playerName() { return mc.getUser().getName(); }

	@Override public double x() { return mc.player.getX(); }

	@Override public double y() { return mc.player.getY(); }

	@Override public double z() { return mc.player.getZ(); }

	@Override public double dx() { return mc.player.getX() - mc.player.xo; }

	@Override public double dy() { return mc.player.getY() - mc.player.yo; }

	@Override public double dz() { return mc.player.getZ() - mc.player.zo; }

	@Override public float yaw() { return mc.player.yRot; }

	@Override public float pitch() { return mc.player.xRot; }

	@Override public float cameraYaw() { return camera0().getYRot(); }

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

	@Override public boolean onGround() { return mc.player.isOnGround(); }

	@Override public boolean sprinting() { return mc.player.isSprinting(); }

	@Override public boolean sneaking() { return mc.player.isCrouching(); }

	@Override public boolean flying() { return mc.player.abilities.flying; }

	@Override public boolean gliding() { return mc.player.isFallFlying(); }

	@Override public float attackStrength() { return mc.player.getAttackStrengthScale(0); }

	@Override public int using() { return mc.player.isUsingItem() ? mc.player.getTicksUsingItem() : 0; }

	// ---- items ----

	private static ItemStack stack(Object o) { return o == null ? ItemStack.EMPTY : (ItemStack) o; }

	@Override public Object slot(int i) { return mc.player.inventory.getItem(i); }

	@Override public Object armorItem(int i) { return mc.player.getItemBySlot(ARMOR[i]); }

	@Override public Object hand() { return mc.player.getMainHandItem(); }

	@Override public Object offhand() { return mc.player.getOffhandItem(); }

	@Override public boolean empty(Object item) { return stack(item).isEmpty(); }

	@Override public int count(Object item) { return stack(item).getCount(); }

	@Override public int maxDamage(Object item) { return stack(item).isDamageableItem() ? stack(item).getMaxDamage() : 0; }

	@Override public int damage(Object item) { return stack(item).getDamageValue(); }

	@Override public String name(Object item) { return stack(item).getHoverName().getString(); }

	@Override public String id(Object item) { return Registry.ITEM.getKey(stack(item).getItem()).getPath(); }

	@Override public Object item(String id) { return new ItemStack(Registry.ITEM.get(new ResourceLocation(id))); }

	@Override public float cooldown(Object item) { return mc.player.getCooldowns().getCooldownPercent(stack(item).getItem(), 0); }

	@Override public List<Effect> effects() {
		List<Effect> out = new ArrayList<>();
		for (MobEffectInstance e : mc.player.getActiveEffects()) {
			Effect x = new Effect();
			x.icon = e.getEffect();
			x.name = e.getEffect().getDisplayName().getString() + (e.getAmplifier() > 0 ? " " + (e.getAmplifier() + 1) : "");
			x.ticks = e.getDuration();
			x.infinite = e.isNoCounter();
			out.add(x);
		}
		return out;
	}

	// ---- the world ----

	@Override public String dimension() { return mc.level.dimension().location().getPath(); }

	@Override public String biome() {
		ResourceLocation id = mc.level.registryAccess().registryOrThrow(Registry.BIOME_REGISTRY).getKey(mc.level.getBiome(mc.player.blockPosition()));
		return id == null ? "Unknown" : HudMods.title(id.getPath());
	}

	@Override public int light(boolean sky) { return mc.level.getBrightness(sky ? LightLayer.SKY : LightLayer.BLOCK, mc.player.blockPosition()); }

	@Override public long dayTime() { return mc.level.getDayTime(); }

	@Override public boolean raining() { return mc.level.isRaining(); }

	@Override public boolean thundering() { return mc.level.isThundering(); }

	@Override public int entities() { return mc.level.getEntityCount(); }

	@Override public double[] spawn() {
		BlockPos p = mc.level.getSharedSpawnPos();
		return new double[] {p.getX() + 0.5, p.getZ() + 0.5};
	}

	private BlockState lastBlock;
	private Target block;

	@Override public Target block() {
		if (!(mc.hitResult instanceof BlockHitResult) || mc.hitResult.getType() != HitResult.Type.BLOCK) return null;
		BlockState s = mc.level.getBlockState(((BlockHitResult) mc.hitResult).getBlockPos());
		if (s == lastBlock) return block;
		lastBlock = s;
		block = new Target();
		block.item = new ItemStack(s.getBlock());
		block.name = s.getBlock().getName().getString();
		block.detail = HudMods.title(Registry.BLOCK.getKey(s.getBlock()).getNamespace());
		return block;
	}

	private static Target target(Entity e) {
		Target t = new Target();
		t.name = e.getDisplayName().getString();
		t.player = e instanceof Player;
		if (e instanceof LivingEntity) {
			LivingEntity l = (LivingEntity) e;
			t.health = l.getHealth();
			t.maxHealth = l.getMaxHealth();
		}
		return t;
	}

	@Override public Target entity() { return mc.crosshairPickEntity == null ? null : target(mc.crosshairPickEntity); }

	@Override public boolean aimingAtMob() { return mc.crosshairPickEntity instanceof LivingEntity; }

	@Override public Target mount() {
		if (!(mc.player.getVehicle() instanceof LivingEntity)) return null;
		LivingEntity v = (LivingEntity) mc.player.getVehicle();
		Target t = target(v);
		if (v.getAttribute(Attributes.MOVEMENT_SPEED) != null) t.speed = v.getAttributeValue(Attributes.MOVEMENT_SPEED) * 42.16;
		if (v.getAttribute(Attributes.JUMP_STRENGTH) != null) {
			double j = v.getAttributeValue(Attributes.JUMP_STRENGTH);
			t.jump = -0.1817584952 * j * j * j + 3.689713992 * j * j + 2.128599134 * j - 0.343930367; // height in blocks
		}
		return t;
	}

	@Override public int breaking() {
		return mc.gameMode == null || !mc.gameMode.isDestroying() ? -1 : (int) (((BreakAccessor) mc.gameMode).epic$progress() * 100);
	}

	private static Spot spot(Entity e, double up, String text, int color) {
		Vec3 p = e.getPosition(mc.getFrameTime());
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
			if (!(e instanceof PrimedTnt) || e.distanceToSqr(mc.player) > 48 * 48) continue;
			float s = ((PrimedTnt) e).getLife() / 20f;
			out.add(spot(e, 1.3, String.format(Locale.ROOT, "%.1f", s), s < 1 ? 0xFFEF4444 : s < 2 ? 0xFFF59E0B : 0xFF22C55E));
		}
		return out;
	}

	@Override public List<Spot> droppedItems(double within) {
		List<Spot> out = new ArrayList<>();
		for (Entity e : mc.level.entitiesForRendering()) {
			// only what the player can see anyway, never through walls
			if (!(e instanceof ItemEntity) || e.distanceToSqr(mc.player) > within * within || !mc.player.canSee(e)) continue;
			ItemStack s = ((ItemEntity) e).getItem();
			out.add(spot(e, 0.7, s.getHoverName().getString() + (s.getCount() > 1 ? " x" + s.getCount() : ""), 0xFFFFFFFF));
			if (out.size() >= 40) break;
		}
		return out;
	}

	private static Camera camera0() { return mc.gameRenderer.getMainCamera(); }

	@Override public double[] camera() {
		Vec3 p = camera0().getPosition();
		return new double[] {p.x, p.y, p.z};
	}

	@Override public double[] aim(double x, double y, double z) {
		Vec3 d = new Vec3(x, y, z).subtract(camera0().getPosition());
		double yaw = Math.toRadians(camera0().getYRot()), pitch = Math.toRadians(camera0().getXRot());
		double fx = -Math.sin(yaw), fz = Math.cos(yaw), flat = d.x * fx + d.z * fz;
		double ahead = flat * Math.cos(pitch) - d.y * Math.sin(pitch), up = d.y * Math.cos(pitch) + flat * Math.sin(pitch), right = -d.x * fz + d.z * fx;
		double k = 1 / Math.tan(Math.toRadians(fov) / 2);
		return new double[] {right * k * mc.getWindow().getHeight() / mc.getWindow().getWidth(), up * k, ahead};
	}

	// ---- doing things ----

	private static boolean telling;

	/** Every new line in the chat. */
	public static void chat(String text) {
		if (!telling) EpicClient.chat(text);
	}

	@Override public void actionBar(String text) { mc.gui.setOverlayMessage(new TextComponent(text), false); }

	@Override public void tell(String text) { tell(new TextComponent(text)); }

	@Override public void tell(String text, String[]... links) {
		TextComponent all = new TextComponent(text);
		for (String[] l : links) all.append(new TextComponent("  \u00a7d\u00a7n" + l[0]).withStyle(s -> s
			.withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, l[1])).withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, new TextComponent(l[2])))));
		tell(all);
	}

	private static void tell(Component text) {
		telling = true;
		try {
			mc.gui.getChat().addMessage(text);
		} finally {
			telling = false;
		}
	}

	@Override public void say(String text) {
		if (mc.player != null) mc.player.chat(text);
	}

	private static void sound(SoundEvent s, float pitch, float volume) { mc.getSoundManager().play(SimpleSoundInstance.forUI(s, pitch, volume)); }

	@Override public void sound(String name) {
		switch (name) {
			case "click": sound(SoundEvents.UI_BUTTON_CLICK, 1.25f, 0.18f); break;
			case "ping": sound(SoundEvents.EXPERIENCE_ORB_PICKUP, 1, 0.6f); break;
			case "hit": sound(SoundEvents.ARROW_HIT_PLAYER, 1.2f, 0.35f); break;
			default: sound(SoundEvents.NOTE_BLOCK_PLING, 0.8f, 0.8f);
		}
	}

	@Override public void sound(String since113, String since19, String before, float volume, float pitch, double x, double y, double z) {
		GameSounds.play("minecraft:" + since113, "player", volume, pitch, x, y, z);
	}

	@Override public void copy(String text) { mc.keyboardHandler.setClipboard(text); }

	@Override public void clearChat() { mc.gui.getChat().clearMessages(false); }

	@Override public void clearToasts() { mc.getToasts().clear(); }

	@Override public int perspective() { return mc.options.getCameraType().ordinal(); }

	@Override public void perspective(int p) { mc.options.setCameraType(CameraType.values()[p]); }

	@Override public void hitboxes(boolean on) { mc.getEntityRenderDispatcher().setRenderHitBoxes(on); }

	@Override public void chunkBorders(boolean on) {
		// there is only a switch, which tells the new state
		if (mc.debugRenderer.switchRenderChunkborder() != on) mc.debugRenderer.switchRenderChunkborder();
	}

	@Override public void smoothCamera(boolean on) { mc.options.smoothCamera = on; }

	@Override public void lowEndSettings() {
		Options o = mc.options;
		o.graphicsMode = GraphicsStatus.FAST;
		o.renderClouds = CloudStatus.OFF;
		o.entityDistanceScaling = 0.5f;
		o.entityShadows = false;
		o.enableVsync = false;
		mc.getWindow().updateVsync(false);
		mc.levelRenderer.allChanged();
		o.save();
	}

	@Override public int option(String name) {
		Options o = mc.options;
		switch (name) {
			case "clouds": return o.renderClouds.ordinal();
			case "shadows": return o.entityShadows ? 1 : 0;
			case "distance": return o.renderDistance;
			case "glint": return glint;
			case "distortion": return Math.round(o.screenEffectScale * 100);
			case "bobbing": return o.bobView ? 1 : 0;
			case "fps": return o.framerateLimit >= 260 ? 0 : o.framerateLimit;
			case "vsync": return o.enableVsync ? 1 : 0;
			default: return 0;
		}
	}

	@Override public void option(String name, int v) {
		Options o = mc.options;
		switch (name) {
			case "clouds": o.renderClouds = CloudStatus.values()[v]; break;
			case "shadows": o.entityShadows = v != 0; break;
			case "distance": o.renderDistance = v; break;
			case "glint": glint = v; break;
			case "distortion": o.screenEffectScale = v / 100f; break;
			case "bobbing": o.bobView = v != 0; break;
			case "fps":
				o.framerateLimit = v == 0 ? 260 : v;
				mc.getWindow().setFramerateLimit(o.framerateLimit);
				break;
			case "vsync":
				o.enableVsync = v != 0;
				mc.getWindow().updateVsync(o.enableVsync);
				break;
			default:
		}
	}

	@Override public void saveOptions() { mc.options.save(); }

	/** This version doesn't blur menus and has no Warden. */
	@Override public boolean ground() {
		int x = mc.player.blockPosition().getX() >> 4, z = mc.player.blockPosition().getZ() >> 4;
		for (int i = 0; i < 25; i++) if (mc.level.getChunkSource().getChunk(x + i % 5 - 2, z + i / 5 - 2, net.minecraft.world.level.chunk.ChunkStatus.FULL, false) == null) return false;
		return true;
	}

	@Override public void glint(com.epicstudios.epiclauncher.client.mods.EnchantGlint m) { Glint.update(m); }

	@Override public Object texture(String name, int w, int h, int[] argb) {
		NativeImage image = new NativeImage(w, h, false);
		for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
			int c = argb[y * w + x]; // the image wants red and blue the other way round
			image.setPixelRGBA(x, y, c & 0xFF00FF00 | c >> 16 & 255 | (c & 255) << 16);
		}
		ResourceLocation id = new ResourceLocation("epiclauncher", name);
		mc.getTextureManager().register(id, new DynamicTexture(image));
		return id;
	}

	@Override public void free(Object texture) { mc.getTextureManager().release((ResourceLocation) texture); }

	@Override public boolean supports(String mod) { return !mod.equals("noblur") && !mod.equals("nodarkness") && !mod.equals("upscaler") && !mod.equals("fasthud"); }
}
