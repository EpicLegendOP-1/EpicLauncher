package com.epicstudios.epiclauncher.legacy;

import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.math.Box;
import net.minecraft.util.Identifier;
import com.epicstudios.epiclauncher.client.EpicClient;
import com.epicstudios.epiclauncher.client.Game;
import com.epicstudios.epiclauncher.client.Key;
import com.epicstudios.epiclauncher.client.Waypoints;
import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.client.Page;
import com.epicstudios.epiclauncher.client.rewind.Playback;
import com.epicstudios.epiclauncher.client.rewind.Rewind;
import com.epicstudios.epiclauncher.client.rewind.Seen;
import com.epicstudios.epiclauncher.legacy.mixin.CameraAccessor;
import com.epicstudios.epiclauncher.legacy.mixin.InteractionAccessor;
import com.epicstudios.epiclauncher.legacy.mixin.ClientTickAccessor;
import com.epicstudios.epiclauncher.legacy.mixin.LanAccessor;
import com.epicstudios.epiclauncher.legacy.mixin.LanPortAccessor;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.block.Block;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.class_1659;
import net.minecraft.client.class_482;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.ConnectScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.entity.EntityRenderDispatcher;
import net.minecraft.client.resource.language.I18n;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.TntEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.player.ClientPlayerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.integrated.IntegratedServer;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.ClickEventAction;
import net.minecraft.text.HoverEvent;
import net.minecraft.text.HoverEventAction;
import net.minecraft.text.LiteralText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResultType;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.LightType;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.Display;
import org.lwjgl.opengl.GL11;

/** Game for Minecraft 1.7.10, where the player's y is that of the eyes. */
public final class LegacyGame extends Game {
	/** Strength of the enchantment glint and of nausea, in percent; this version has no options for them. */
	public static int glint = 100, distortion = 100;

	private static MinecraftClient mc() { return MinecraftClient.getInstance(); }

	private static ClientPlayerEntity player() { return mc().field_3805; }

	private static GameOptions options() { return mc().options; }

	private static final String VERSION = FabricLoader.getInstance().getModContainer("minecraft").get().getMetadata().getVersion().getFriendlyString();

	/** For mixins, which are in another package. */
	public static boolean ridden(Entity e) { return Old.ridden(e); }

	public static float tickDelta() { return ((ClientTickAccessor) mc()).epic$ticker().tickDelta; }

	// ---- keys ----

	private static int code(int key) {
		switch (key) {
			case NONE: return 0;
			case RSHIFT: return Keyboard.KEY_RSHIFT;
			case F7: return Keyboard.KEY_F7;
			case F8: return Keyboard.KEY_F8;
			case F9: return Keyboard.KEY_F9;
			case LALT: return Keyboard.KEY_LMENU;
			default: return Keyboard.getKeyIndex(String.valueOf((char) key));
		}
	}

	@Override public Key key(String id, String title, int def) { return new LegacyKey(new KeyBinding(title, code(def), "Epic Client"), true); }

	private final Map<KeyBinding, Key> wrapped = new IdentityHashMap<KeyBinding, Key>();

	private Key wrap(KeyBinding k) {
		Key w = wrapped.get(k);
		if (w == null) wrapped.put(k, w = new LegacyKey(k, false));
		return w;
	}

	@Override public Key forward() { return wrap(options().forwardKey); }

	@Override public Key back() { return wrap(options().backKey); }

	@Override public Key left() { return wrap(options().leftKey); }

	@Override public Key right() { return wrap(options().rightKey); }

	@Override public Key jump() { return wrap(options().jumpKey); }

	@Override public Key sneak() { return wrap(options().sneakKey); }

	@Override public Key sprint() { return wrap(options().sprintKey); }

	@Override public Key attack() { return wrap(options().attackKey); }

	@Override public Key use() { return wrap(options().useKey); }

	@Override public Key.Press mouse(int button) { return new Key.Press(0, LegacyKey.name(button - 100), false); }

	// ---- screens ----

	@Override public void show(Object screen) { mc().setScreen(screen instanceof Page ? new PageScreen((Page) screen) : (Screen) screen); }

	@Override public Object screen() {
		Screen s = mc().currentScreen;
		return s instanceof PageScreen ? ((PageScreen) s).page : s;
	}

	@Override public boolean chatOpen() { return mc().currentScreen instanceof ChatScreen; }

	// ---- the game ----

	@Override public String version() { return VERSION; }

	@Override public String config() { return FabricLoader.getInstance().getConfigDir().toString(); }

	@Override public void warn(String text, Throwable e) { LegacyMod.LOG.warn(text, e); }

	@Override public boolean inWorld() { return mc().world != null && player() != null; }

	@Override public boolean hudHidden() { return options().hudHidden || options().debugEnabled; }

	@Override public boolean windowActive() { return Display.isActive(); }

	@Override public int fps() { return Seen.or(Seen.FPS, ClientTickAccessor.epic$fps()); }

	@Override public int ping() {
		if (Seen.now != null) return Seen.or(Seen.PING, 0);
		if (mc().getNetworkHandler() == null || player() == null) return 0;
		for (Object o : mc().getNetworkHandler().field_7911) if (((class_482) o).field_1679.equals(playerName())) return ((class_482) o).field_1680;
		return 0;
	}

	@Override public int players() { return Seen.now != null ? Seen.or(Seen.PLAYERS, 0) : mc().getNetworkHandler() == null ? 0 : mc().getNetworkHandler().field_7911.size(); }

	@Override public UUID playerId() { return mc().field_3805 == null ? null : mc().field_3805.getUuid(); }

	@Override public UUID playerNamed(String name) {
		if (mc().world != null) for (Object p : mc().world.playerEntities) if (((PlayerEntity) p).getTranslationKey().equals(name)) return ((PlayerEntity) p).getUuid();
		return null;
	}

	@Override public Collection<UUID> playerIds() {
		Set<UUID> ids = new HashSet<UUID>();
		// the player list only has names in this version, so these are the players nearby
		if (mc().world != null) for (Object p : mc().world.playerEntities) ids.add(((PlayerEntity) p).getUuid());
		return ids;
	}

	@Override public double[] body(UUID player) {
		PlayerEntity p = mc().world == null || mc().isPaused() ? null : mc().world.getPlayerByUuid(player);
		return p == null || p.isInvisible() ? null : new double[] {p.x, p.boundingBox.minY, p.z, p.bodyYaw};
	}

	@Override public double floor(double x, double y, double z) {
		if (mc().world == null || mc().field_3805 == null) return -1000;
		double most = y + 1.25, top = -1000;
		for (Object o : mc().world.doesBoxCollide(mc().field_3805, Box.of(x - 0.05, y - 5, z - 0.05, x + 0.05, most, z + 0.05))) {
			Box b = (Box) o;
			if (b.minY > most) continue;
			if (b.maxY > most) return Double.NaN;
			top = Math.max(top, b.maxY);
		}
		return top;
	}

	/** This version has a switch for the cape only. */
	@Override public int parts(UUID player) { return -1; }

	@Override public void parts(int bits) {}

	@Override public void dust(double x, double y, double z, int rgb, float size) { if (mc().world != null) Old.spark(x, y, z, rgb, size); }

	@Override public boolean singleplayer() { return Playback.active() != null ? Playback.active().recording.meta.server == null : mc().getServer() != null; }

	@Override public String server() {
		if (Playback.active() != null) return Playback.active().recording.meta.server;
		ServerInfo s = mc().getCurrentServerEntry();
		return s == null || singleplayer() ? null : s.address;
	}

	@Override public String world() {
		String s = server();
		return s != null ? Waypoints.place(s) : Playback.active() != null ? Playback.active().recording.meta.world : singleplayer() ? mc().getServer().getLevelName() : "world";
	}

	// ---- playing together ----

	@Override public int lanPort() {
		IntegratedServer s = mc().getServer();
		if (s == null || !s.isPublished()) return 0;
		Object p = ((LanAccessor) s).epic$pinger();
		return p == null ? 0 : Integer.parseInt(((LanPortAccessor) p).epic$port());
	}

	@Override public int openLan() {
		IntegratedServer s = mc().getServer();
		if (s == null) return 0;
		if (!s.isPublished()) Old.openLan(s);
		return lanPort();
	}

	// "local" as in Minecraft's own list: the host decides whether a player without a Microsoft account may come in
	@Override public void join(String address, String friend) { go(address, friend, true); }

	@Override public void joinServer(String address, String name) { go(address, name, false); }

	private void go(String address, String name, boolean lan) {
		if (mc().world != null) {
			mc().world.disconnect();
			mc().connect(null);
		}
		mc().setScreen(new ConnectScreen(new TitleScreen(), mc(), new ServerInfo(name, address, lan)));
	}

	@Override public void leave(String why) {
		if (mc().getNetworkHandler() != null) mc().getNetworkHandler().getClientConnection().disconnect(new LiteralText(why));
	}

	@Override public boolean operator(final UUID player, final boolean on) {
		final IntegratedServer s = mc().getServer();
		// only this server's own check with Mojang makes the id worth anything
		if (s == null || !s.isOnlineMode() || Old.player(s, player) == null) return false;
		Old.onServer(s, () -> {
			ServerPlayerEntity p = Old.player(s, player);
			if (p == null) return;
			if (on) s.getPlayerManager().op(p.getGameProfile());
			else s.getPlayerManager().deop(p.getGameProfile());
		});
		return true;
	}

	@Override public String pack() {
		List<?> on = mc().getResourcePackLoader().getSelectedResourcePacks();
		return on.isEmpty() ? "Default" : ((class_1659) on.get(0)).method_5914();
	}

	private String card;

	@Override public String graphicsCard() {
		if (card == null) card = GL11.glGetString(GL11.GL_RENDERER);
		return card;
	}

	// ---- the player ----

	@Override public String playerName() { return mc().getSession().getUsername(); }

	@Override public double x() { return player().x; }

	@Override public double y() { return player().boundingBox.minY; }

	@Override public double z() { return player().z; }

	@Override public double dx() { return player().x - player().prevX; }

	@Override public double dy() { return player().y - player().prevY; }

	@Override public double dz() { return player().z - player().prevZ; }

	@Override public float yaw() { return player().yaw; }

	@Override public float pitch() { return player().pitch; }

	@Override public float cameraYaw() {
		float y = Modules.FREELOOK.active() ? Modules.FREELOOK.yaw() : player().yaw;
		return options().perspective == 2 ? y + 180 : y;
	}

	@Override public float health() { return player().getHealth(); }

	@Override public float maxHealth() { return player().getMaxHealth(); }

	@Override public float absorption() { return player().getAbsorption(); }

	@Override public int food() { return player().getHungerManager().getFoodLevel(); }

	@Override public float saturation() { return player().getHungerManager().getSaturationLevel(); }

	@Override public int armor() { return player().getArmorProtectionValue(); }

	@Override public int level() { return player().experienceLevel; }

	@Override public float levelProgress() { return player().experienceProgress; }

	@Override public int air() { return player().getAir(); }

	@Override public int maxAir() { return 300; }

	@Override public boolean onGround() { return player().onGround; }

	@Override public boolean sprinting() { return player().isSprinting(); }

	@Override public boolean sneaking() { return player().isSneaking(); }

	@Override public boolean flying() { return player().abilities.flying; }

	@Override public boolean gliding() { return Old.gliding(player()); }

	@Override public float attackStrength() { return Old.attackStrength(player()); }

	@Override public int using() { return Old.using(player()) ? Old.useTicks(player()) : 0; }

	// ---- items ----

	@Override public Object slot(int i) { return player().inventory.getInvStack(i); }

	@Override public Object armorItem(int i) { return player().inventory.getArmor(3 - i); }

	@Override public Object hand() { return player().inventory.getMainHandStack(); }

	@Override public Object offhand() { return Old.offhand(player()); }

	@Override public boolean empty(Object item) { return Old.count((ItemStack) item) <= 0; }

	@Override public int count(Object item) { return Old.count((ItemStack) item); }

	@Override public int maxDamage(Object item) { return item != null && ((ItemStack) item).isDamageable() ? ((ItemStack) item).getMaxDamage() : 0; }

	@Override public int damage(Object item) { return item == null ? 0 : ((ItemStack) item).getDamage(); }

	@Override public String name(Object item) { return item == null ? "" : ((ItemStack) item).getCustomName(); }

	@Override public String id(Object item) {
		String id = item == null ? null : Item.REGISTRY.getId(((ItemStack) item).getItem());
		return id == null ? "air" : id.substring(id.indexOf(':') + 1);
	}

	@Override public Object item(String id) {
		Item i = (Item) Item.REGISTRY.get("minecraft:" + (id.equals("grass_block") ? "grass" : id));
		return i == null ? null : new ItemStack(i);
	}

	@Override public float cooldown(Object item) { return item == null ? 0 : Old.cooldown(player(), (ItemStack) item); }

	@Override public List<Effect> effects() {
		List<Effect> out = new ArrayList<Effect>();
		for (Object o : player().getStatusEffectInstances()) {
			StatusEffectInstance e = (StatusEffectInstance) o;
			Effect x = new Effect();
			x.icon = Old.effect(e);
			x.name = I18n.translate(e.getTranslationKey()) + (e.getAmplifier() > 0 ? " " + (e.getAmplifier() + 1) : "");
			x.ticks = e.getDuration();
			x.infinite = e.isPermanent();
			out.add(x);
		}
		return out;
	}

	// ---- the world ----

	@Override public String dimension() {
		int d = player().dimension;
		return d == -1 ? "the_nether" : d == 1 ? "the_end" : "overworld";
	}

	@Override public String biome() { return Old.name(mc().world.getBiome(MathHelper.floor(x()), MathHelper.floor(z()))); }

	@Override public int light(boolean sky) {
		int y = Math.max(0, Math.min(255, MathHelper.floor(y())));
		return mc().world.method_3667(sky ? LightType.SKY : LightType.BLOCK, MathHelper.floor(x()), y, MathHelper.floor(z()));
	}

	@Override public long dayTime() { return mc().world.getTimeOfDay(); }

	@Override public boolean raining() { return mc().world.getLevelProperties().isRaining(); }

	@Override public boolean thundering() { return mc().world.getLevelProperties().isThundering(); }

	@Override public int entities() { return mc().world.loadedEntities.size(); }

	@Override public double[] spawn() {
		BlockPos p = mc().world.getWorldSpawnPos();
		return new double[] {p.x + 0.5, p.z + 0.5};
	}

	private Block lastBlock;
	private int lastData;
	private Target block;

	@Override public Target block() {
		BlockHitResult hit = mc().result;
		if (hit == null || hit.hitResult != HitResultType.BLOCK) return null;
		Block b = mc().world.getBlock(hit.x, hit.y, hit.z);
		int data = mc().world.getBlockData(hit.x, hit.y, hit.z);
		if (b == lastBlock && data == lastData) return block;
		lastBlock = b;
		lastData = data;
		block = new Target();
		Item i = Item.fromBlock(b);
		ItemStack stack = i == null ? null : new ItemStack(i, 1, b.method_431(data));
		block.item = stack;
		block.name = stack == null ? b.getTranslatedName() : stack.getCustomName();
		block.detail = "Minecraft";
		return block;
	}

	private static Target target(Entity e) {
		Target t = new Target();
		t.name = e.getName().asFormattedString();
		t.player = e instanceof PlayerEntity;
		if (e instanceof LivingEntity) {
			t.health = ((LivingEntity) e).getHealth();
			t.maxHealth = ((LivingEntity) e).getMaxHealth();
		}
		return t;
	}

	@Override public Target entity() { return mc().targetedEntity == null ? null : target(mc().targetedEntity); }

	@Override public boolean aimingAtMob() { return mc().targetedEntity instanceof LivingEntity; }

	@Override public Target mount() {
		if (!(Old.vehicle(player()) instanceof LivingEntity)) return null;
		LivingEntity v = (LivingEntity) Old.vehicle(player());
		Target t = target(v);
		t.speed = v.initializeAttribute(EntityAttributes.GENERIC_MOVEMENT_SPEED).getValue() * 42.16;
		double j = Old.jump(v);
		if (j >= 0) t.jump = -0.1817584952 * j * j * j + 3.689713992 * j * j + 2.128599134 * j - 0.343930367; // height in blocks
		return t;
	}

	@Override public int breaking() {
		if (mc().interactionManager == null || !((InteractionAccessor) mc().interactionManager).epic$breaking()) return -1;
		return Math.min(100, (int) (((InteractionAccessor) mc().interactionManager).epic$progress() * 100));
	}

	private static Spot spot(Entity e, double up, String text, int color) {
		float t = tickDelta();
		Spot s = new Spot();
		s.x = e.prevTickX + (e.x - e.prevTickX) * t;
		s.y = e.prevTickY + (e.y - e.prevTickY) * t + up;
		s.z = e.prevTickZ + (e.z - e.prevTickZ) * t;
		s.text = text;
		s.color = color;
		return s;
	}

	@Override public List<Spot> tnt() {
		List<Spot> out = new ArrayList<Spot>();
		for (Object o : mc().world.loadedEntities) {
			Entity e = (Entity) o;
			if (!(e instanceof TntEntity) || e.squaredDistanceTo(player()) > 48 * 48) continue;
			float s = Old.fuse((TntEntity) e) / 20f;
			out.add(spot(e, 1.3, String.format(Locale.ROOT, "%.1f", s), s < 1 ? 0xFFEF4444 : s < 2 ? 0xFFF59E0B : 0xFF22C55E));
		}
		return out;
	}

	@Override public List<Spot> droppedItems(double within) {
		List<Spot> out = new ArrayList<Spot>();
		for (Object o : mc().world.loadedEntities) {
			Entity e = (Entity) o;
			// only what the player can see anyway, never through walls
			if (!(e instanceof ItemEntity) || e.squaredDistanceTo(player()) > within * within || !player().canSee(e)) continue;
			ItemStack s = ((ItemEntity) e).getItemStack();
			if (s == null) continue;
			out.add(spot(e, 0.7, s.getCustomName() + (Old.count(s) > 1 ? " x" + Old.count(s) : ""), 0xFFFFFFFF));
			if (out.size() >= 40) break;
		}
		return out;
	}

	@Override public double[] camera() {
		Entity e = mc().field_6279;
		float t = tickDelta();
		return new double[] {e.prevX + (e.x - e.prevX) * t, e.prevY + (e.y - e.prevY) * t, e.prevZ + (e.z - e.prevZ) * t};
	}

	private static float[] times(FloatBuffer m, float x, float y, float z, float w) {
		float[] o = new float[4];
		for (int i = 0; i < 4; i++) o[i] = m.get(i) * x + m.get(4 + i) * y + m.get(8 + i) * z + m.get(12 + i) * w;
		return o;
	}

	@Override public double[] aim(double x, double y, double z) {
		// Minecraft keeps the matrices of the last frame; they are relative to the eyes of the player
		Entity e = mc().field_6279;
		float t = tickDelta();
		float[] v = times(CameraAccessor.epic$model(), (float) (x - (e.prevTickX + (e.x - e.prevTickX) * t)),
			(float) (y - (e.prevTickY + (e.y - e.prevTickY) * t)), (float) (z - (e.prevTickZ + (e.z - e.prevTickZ) * t)), 1);
		float[] c = times(CameraAccessor.epic$projection(), v[0], v[1], v[2], v[3]);
		return new double[] {c[0], c[1], c[3]};
	}

	// ---- doing things ----

	private static boolean telling;

	/** Every new line in the chat. */
	public static void chat(String text) {
		if (!telling) EpicClient.chat(text);
	}

	@Override public void actionBar(String text) { mc().inGameHud.setOverlayMessage(text, false); }

	@Override public void tell(String text) { tell(new LiteralText(text)); }

	@Override public void tell(String text, String[]... links) {
		Text all = new LiteralText(text);
		for (String[] l : links) all.append(new LiteralText("  \u00a7d\u00a7n" + l[0]).setStyle(new Style()
			.setClickEvent(new ClickEvent(ClickEventAction.RUN_COMMAND, l[1])).setHoverEvent(new HoverEvent(HoverEventAction.SHOW_TEXT, new LiteralText(l[2])))));
		tell(all);
	}

	private static void tell(Text text) {
		telling = true;
		try {
			mc().inGameHud.getChatHud().addMessage(text);
		} finally {
			telling = false;
		}
	}

	@Override public void say(String text) { if (player() != null) mc().field_3805.method_1262(text); }

	@Override public void sound(String name) {
		Old.sound(name, name.equals("hit") ? 1.2f : name.equals("alert") ? 0.8f : 1);
	}

	@Override public void sound(String since113, String since19, String before, float volume, float pitch, double x, double y, double z) {
		LegacySounds.play("minecraft:" + before, "player", volume, pitch, x, y, z);
	}

	@Override public double[] starHold() { return new double[] {0.6296, 8.4508, -4.7332, -0.1967, 0.9448, -0.262, 0.253, -0.2092, -0.9446, 0.5625}; }

	@Override public double[] swordHold() { return new double[] {-1.36, 8.94, 1.08, -0.1724}; }

	@Override public void copy(String text) { Screen.setClipboard(text); }

	@Override public void clearChat() { Old.clearChat(); }

	@Override public void clearToasts() { Old.clearToasts(); }

	@Override public int perspective() { return options().perspective; }

	@Override public void perspective(int p) {
		options().perspective = p;
	}

	@Override public void hitboxes(boolean on) { EntityRenderDispatcher.renderHitboxes = on; }

	@Override public void chunkBorders(boolean on) { Old.chunkBorders(on); }

	@Override public void smoothCamera(boolean on) { options().smoothCameraEnabled = on; }

	@Override public void drawHud(Runnable draw) { Speed.hud(0, draw); }

	@Override public void lowEndSettings() {
		GameOptions o = options();
		o.fancyGraphics = false;
		o.ao = 0;
		o.renderClouds = false;
		o.particle = 1;
		if (o.vsync) {
			o.vsync = false;
			Display.setVSyncEnabled(false);
		}
		o.save();
		if (mc().world != null) mc().worldRenderer.reload();
	}

	@Override public int option(String name) {
		GameOptions o = options();
		if (name.equals("clouds")) return o.renderClouds ? 2 : 0;
		if (name.equals("shadows")) return 1;
		if (name.equals("distance")) return o.viewDistance;
		if (name.equals("glint")) return glint;
		if (name.equals("distortion")) return distortion;
		if (name.equals("bobbing")) return o.bobView ? 1 : 0;
		if (name.equals("fps")) return o.maxFramerate >= 260 ? 0 : o.maxFramerate;
		if (name.equals("vsync")) return o.vsync ? 1 : 0;
		return 0;
	}

	@Override public void option(String name, int v) {
		GameOptions o = options();
		if (name.equals("clouds")) o.renderClouds = v != 0;
		else if (name.equals("distance")) o.viewDistance = v;
		else if (name.equals("glint")) glint = v;
		else if (name.equals("distortion")) distortion = v;
		else if (name.equals("bobbing")) o.bobView = v != 0;
		else if (name.equals("fps")) o.maxFramerate = v == 0 ? 260 : v;
		else if (name.equals("vsync")) {
			o.vsync = v != 0;
			Display.setVSyncEnabled(o.vsync);
		}
	}

	@Override public void saveOptions() { options().save(); }

	@Override public boolean ground() {
		int x = MathHelper.floor(x()) >> 4, z = MathHelper.floor(z()) >> 4;
		for (int i = 0; i < 25; i++) if (mc().world.getChunk(x + i % 5 - 2, z + i / 5 - 2).isEmpty()) return false;
		return true;
	}

	@Override public Object texture(String name, int w, int h, int[] argb) {
		Identifier id = new Identifier("epiclauncher", name);
		NativeImageBackedTexture t = new NativeImageBackedTexture(w, h);
		System.arraycopy(argb, 0, t.getPixels(), 0, w * h);
		t.upload();
		mc().getTextureManager().loadTexture(id, t);
		return id;
	}

	@Override public void free(Object texture) { mc().getTextureManager().close((Identifier) texture); }

	@Override public boolean supports(String mod) { return !Old.MISSING.contains(mod) && (!mod.equals("rewind") || Rewind.I != null); }
}
