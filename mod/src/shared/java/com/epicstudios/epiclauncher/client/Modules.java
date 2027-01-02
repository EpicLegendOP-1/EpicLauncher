package com.epicstudios.epiclauncher.client;

import com.epicstudios.epiclauncher.client.mods.BattleBoost;
import com.epicstudios.epiclauncher.client.mods.Emotes;
import com.epicstudios.epiclauncher.client.mods.EnchantGlint;
import com.epicstudios.epiclauncher.client.mods.EpicCapes;
import com.epicstudios.epiclauncher.client.mods.EpicLogo;
import com.epicstudios.epiclauncher.client.mods.FpsUpscaler;
import com.epicstudios.epiclauncher.client.mods.HudMods;
import com.epicstudios.epiclauncher.client.mods.MoreHud;
import com.epicstudios.epiclauncher.client.mods.MoreMods;
import com.epicstudios.epiclauncher.client.mods.MotionBlur;
import com.epicstudios.epiclauncher.client.mods.Pets;
import com.epicstudios.epiclauncher.client.mods.Screenshots;
import com.epicstudios.epiclauncher.client.mods.UtilityMods;
import com.epicstudios.epiclauncher.client.mods.VisualMods;
import com.epicstudios.epiclauncher.client.rewind.RewindMod;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Every Epic Client mod. */
public final class Modules {
	private static final List<Module> LIST = new ArrayList<Module>();
	public static final List<Module> ALL = Collections.unmodifiableList(LIST);

	public static final RewindMod REWIND = add(new RewindMod());

	static {
		HudMods.addAll(LIST);
	}

	static {
		MoreHud.addAll(LIST);
	}

	public static final VisualMods.Zoom ZOOM = add(new VisualMods.Zoom());
	public static final VisualMods.Freelook FREELOOK = add(new VisualMods.Freelook());
	public static final VisualMods.Fullbright FULLBRIGHT = add(new VisualMods.Fullbright());
	public static final VisualMods.Crosshair CROSSHAIR = add(new VisualMods.Crosshair());
	public static final VisualMods.LowFire LOW_FIRE = add(new VisualMods.LowFire());
	public static final VisualMods.LowShield LOW_SHIELD = add(new VisualMods.LowShield());
	public static final VisualMods.ShieldFix SHIELD_FIX = add(new VisualMods.ShieldFix());
	public static final EnchantGlint GLINT = add(new EnchantGlint());
	public static final VisualMods.HandView HAND_VIEW = add(new VisualMods.HandView());
	public static final VisualMods.BlockOutline OUTLINE = add(new VisualMods.BlockOutline());
	public static final VisualMods.Hitboxes HITBOXES = add(new VisualMods.Hitboxes());
	public static final VisualMods.HitColor HIT_COLOR = add(new VisualMods.HitColor());
	public static final VisualMods.NoHurtCam HURT_CAM = add(new VisualMods.NoHurtCam());
	public static final VisualMods.TimeChanger TIME = add(new VisualMods.TimeChanger());
	public static final VisualMods.WeatherChanger WEATHER = add(new VisualMods.WeatherChanger());
	public static final VisualMods.FovChanger FOV = add(new VisualMods.FovChanger());
	public static final MotionBlur MOTION_BLUR = add(new MotionBlur());
	public static final VisualMods.ScoreboardMod SCOREBOARD = add(new VisualMods.ScoreboardMod());
	public static final VisualMods.BossBar BOSS_BAR = add(new VisualMods.BossBar());
	public static final VisualMods.TabEditor TAB = add(new VisualMods.TabEditor());
	public static final EpicLogo LOGO = add(new EpicLogo());
	public static final EpicCapes CAPES = add(new EpicCapes());
	public static final Emotes EMOTES = add(new Emotes());
	public static final Pets PETS = add(new Pets());
	public static final VisualMods.Nametags NAMETAGS = add(new VisualMods.Nametags());
	public static final VisualMods.CleanView CLEAN_VIEW = add(new VisualMods.CleanView());
	public static final VisualMods.WaypointsMod WAYPOINTS = add(new VisualMods.WaypointsMod());
	public static final UtilityMods.ToggleSprint SPRINT = add(new UtilityMods.ToggleSprint());
	public static final UtilityMods.Chat CHAT = add(new UtilityMods.Chat());
	public static final Screenshots SCREENSHOTS = add(new Screenshots());
	public static final UtilityMods.FpsBoost BOOST = add(new UtilityMods.FpsBoost());
	public static final BattleBoost BATTLE = add(new BattleBoost());
	public static final FpsUpscaler UPSCALER = add(new FpsUpscaler());
	public static final UtilityMods.DynamicFps DYNAMIC_FPS = add(new UtilityMods.DynamicFps());

	public static final MoreMods.Streamer STREAMER = add(new MoreMods.Streamer());
	public static final MoreMods.DeathPoint DEATH_POINT = add(new MoreMods.DeathPoint());
	public static final MoreMods.AutoGG AUTO_GG = add(new MoreMods.AutoGG());
	public static final MoreMods.ChatPing CHAT_PING = add(new MoreMods.ChatPing());
	public static final MoreMods.AutoHide AUTO_HIDE = add(new MoreMods.AutoHide());
	public static final MoreMods.ChunkBorders CHUNK_BORDERS = add(new MoreMods.ChunkBorders());
	public static final MoreMods.Adaptive ADAPTIVE = add(new MoreMods.Adaptive());
	public static final MoreMods.IdleFps IDLE_FPS = add(new MoreMods.IdleFps());
	public static final MoreMods.MenuFps MENU_FPS = add(new MoreMods.MenuFps());
	public static final MoreMods.MemorySaver MEMORY_SAVER = add(new MoreMods.MemorySaver());

	static {
		LIST.add(new MoreMods.ColorFilter());
		LIST.add(new MoreMods.LowHealth());
		LIST.add(new MoreMods.HitMarker());
		LIST.add(new MoreMods.HitSound());
		LIST.add(new MoreMods.Cinematic());
		LIST.add(new MoreMods.QuickView());
		LIST.add(new MoreMods.NoToasts());
		LIST.add(new MoreMods.TntTimer());
		LIST.add(new MoreMods.ItemLabels());
		LIST.add(new MoreMods.CopyCoords());
		LIST.add(new MoreMods.Macros());
		LIST.add(new MoreMods.ClearChat());
		LIST.add(new MoreMods.BreakReminder());
		LIST.add(new MoreMods.ArmorAlert());
		LIST.add(new MoreMods.EffectAlert());
		LIST.add(new MoreMods.FullAlert());
		LIST.add(new MoreMods.HungerAlert());
		LIST.add(new MoreMods.ArrowAlert());
		LIST.add(new MoreMods.LagNotifier());
		LIST.add(new MoreMods.DistanceKeys());
		MoreMods.addOptions(LIST);
		MOTION_BLUR.fresh = SHIELD_FIX.fresh = GLINT.fresh = UPSCALER.fresh = true;
		WAYPOINTS.fresh = LOGO.fresh = NAMETAGS.fresh = CAPES.fresh = EMOTES.fresh = PETS.fresh = BATTLE.fresh = SCREENSHOTS.fresh = true;
		if (!Screenshots.possible()) LIST.remove(SCREENSHOTS);
		// some mods make no sense in some Minecraft versions, for example elytras in 1.8.9
		for (int i = LIST.size() - 1; i >= 0; i--) if (!Game.I.supports(LIST.get(i).id)) LIST.remove(i);
	}

	/** Mods that draw at places in the world, so their part of the HUD moves with the camera in every frame. */
	public static final Module[] PINNED = {WAYPOINTS, find("tnt"), find("itemlabels")};

	private Modules() {}

	public static Module find(String id) {
		for (Module m : ALL) if (m.id.equals(id)) return m;
		return null;
	}

	/** The frame limit after the mods that lower it. */
	public static int fpsLimit(int real) {
		return DYNAMIC_FPS.limit(IDLE_FPS.limit(MENU_FPS.limit(real)));
	}

	private static <M extends Module> M add(M m) {
		LIST.add(m);
		return m;
	}
}
