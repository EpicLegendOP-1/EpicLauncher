package com.epicstudios.epiclauncher.client.mods;

import com.epicstudios.epiclauncher.client.Module;
import com.epicstudios.epiclauncher.client.Setting;
import com.epicstudios.epiclauncher.client.rewind.Playback;

/**
 * A limit for particles that only counts while very many appear at once, when FPS would drop the most. FPS Boost leaves
 * out a share of them all the time.
 */
public final class BattleBoost extends Module {
	private final Setting.Num particles = num("particles", "Most particles a second", 600, 100, 3000, 100, "");

	/** Particles that may still be added, refilled every tick. Half a second's worth fits, so short bursts look the same. */
	private double left;
	/** Particles that were asked for in this tick and in the one before. */
	private int asked, before;
	private double turn;

	public BattleBoost() {
		super("battle", "Battle Boost", "Keeps FPS up in big fights by showing fewer particles.", Category.PERFORMANCE, "sword", true);
	}

	@Override
	public void onEnable() { left = particles.get() / 2; }

	@Override
	public void tick() {
		left = Math.min(particles.get() / 2, left + particles.get() / 20);
		before = asked;
		asked = 0;
	}

	/** Called for every new particle. In a replay the clock runs differently, so all of them stay. */
	public boolean dropParticle() {
		if (Emotes.drawing || !enabled() || Playback.active() != null) return false;
		asked++;
		if (left < 1) return true;
		double each = particles.get() / 20;
		if (left < particles.get() / 4 && before > each) {
			// spread over the tick, or the first explosion would get all of them and the others none
			turn += each / before;
			if (turn < 1) return true;
			turn--;
		}
		left--;
		return false;
	}
}
