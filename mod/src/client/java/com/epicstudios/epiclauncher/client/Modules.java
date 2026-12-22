package com.epicstudios.epiclauncher.client;

import com.epicstudios.epiclauncher.client.mods.HudMods;
import com.epicstudios.epiclauncher.client.mods.UtilityMods;
import com.epicstudios.epiclauncher.client.mods.VisualMods;
import com.epicstudios.epiclauncher.client.rewind.RewindMod;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Every Epic Client mod. */
public final class Modules {
	private static final List<Module> LIST = new ArrayList<>();
	public static final List<Module> ALL = Collections.unmodifiableList(LIST);

	public static final RewindMod REWIND = add(new RewindMod());

	static {
		HudMods.addAll(LIST);
	}

	public static final VisualMods.Zoom ZOOM = add(new VisualMods.Zoom());
	public static final VisualMods.Freelook FREELOOK = add(new VisualMods.Freelook());
	public static final VisualMods.Fullbright FULLBRIGHT = add(new VisualMods.Fullbright());
	public static final VisualMods.Crosshair CROSSHAIR = add(new VisualMods.Crosshair());
	public static final VisualMods.LowFire LOW_FIRE = add(new VisualMods.LowFire());
	public static final VisualMods.LowShield LOW_SHIELD = add(new VisualMods.LowShield());
	public static final VisualMods.HandView HAND_VIEW = add(new VisualMods.HandView());
	public static final VisualMods.BlockOutline OUTLINE = add(new VisualMods.BlockOutline());
	public static final VisualMods.Hitboxes HITBOXES = add(new VisualMods.Hitboxes());
	public static final VisualMods.HitColor HIT_COLOR = add(new VisualMods.HitColor());
	public static final VisualMods.NoHurtCam HURT_CAM = add(new VisualMods.NoHurtCam());
	public static final VisualMods.TimeChanger TIME = add(new VisualMods.TimeChanger());
	public static final VisualMods.WeatherChanger WEATHER = add(new VisualMods.WeatherChanger());
	public static final VisualMods.FovChanger FOV = add(new VisualMods.FovChanger());
	public static final VisualMods.ScoreboardMod SCOREBOARD = add(new VisualMods.ScoreboardMod());
	public static final VisualMods.BossBar BOSS_BAR = add(new VisualMods.BossBar());
	public static final VisualMods.TabEditor TAB = add(new VisualMods.TabEditor());
	public static final VisualMods.CleanView CLEAN_VIEW = add(new VisualMods.CleanView());
	public static final VisualMods.WaypointsMod WAYPOINTS = add(new VisualMods.WaypointsMod());
	public static final UtilityMods.ToggleSprint SPRINT = add(new UtilityMods.ToggleSprint());
	public static final UtilityMods.Chat CHAT = add(new UtilityMods.Chat());
	public static final UtilityMods.FpsBoost BOOST = add(new UtilityMods.FpsBoost());
	public static final UtilityMods.DynamicFps DYNAMIC_FPS = add(new UtilityMods.DynamicFps());

	private Modules() {}

	private static <M extends Module> M add(M m) {
		LIST.add(m);
		return m;
	}
}
