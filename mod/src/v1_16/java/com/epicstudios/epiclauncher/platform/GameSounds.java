package com.epicstudios.epiclauncher.platform;

import com.epicstudios.epiclauncher.client.mixin.SoundAccessor;
import com.epicstudios.epiclauncher.client.rewind.Session;
import com.epicstudios.epiclauncher.client.rewind.SoundTrack;
import java.io.IOException;
import java.io.InputStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.resources.sounds.TickableSoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;

/** Hands Minecraft's sounds to Epic Rewind: all of them to a video, and those of the player's clicks to a recording. */
public final class GameSounds {
	private GameSounds() {}

	/** Buttons of menus, not of the world. */
	private static boolean menu(SoundInstance s) {
		String c = s.getSource().getName();
		return c.equals("master") || c.equals("ui");
	}

	/** Called for every sound that starts. True when it goes into a video and must not be heard now. */
	public static boolean take(SoundInstance s) {
		SoundTrack t = SoundTrack.now();
		if (t == null) {
			Session r = Session.listening();
			if (r != null && s instanceof AbstractSoundInstance && !menu(s))
				r.sound(s.getLocation().toString(), s.getSource().getName(), ((SoundAccessor) s).epic$volume(), ((SoundAccessor) s).epic$pitch(), s.getX(), s.getY(), s.getZ());
			return false;
		}
		if (menu(s)) return false;
		// the music is picked by chance and was not what the player heard
		if (s.getSource() == SoundSource.MUSIC || !s.canPlaySound() || s.resolve(Minecraft.getInstance().getSoundManager()) == null || s.getSound() == SoundManager.EMPTY_SOUND) return true;
		t.play(new Playing(s));
		return true;
	}

	/** Plays a sound that take() stored. */
	public static void play(String event, String category, float volume, float pitch, double x, double y, double z) {
		for (SoundSource c : SoundSource.values()) if (c.getName().equals(category)) Minecraft.getInstance().getSoundManager().play(
			new SimpleSoundInstance(new ResourceLocation(event), c, volume, pitch, false, 0, SoundInstance.Attenuation.LINEAR, x, y, z, false));
	}

	private static final class Playing extends SoundTrack.Sound {
		private final SoundInstance s;

		Playing(SoundInstance s) {
			super(s);
			this.s = s;
		}

		@Override public String event() { return s.getLocation().toString(); }

		@Override public String category() { return s.getSource().getName(); }

		@Override public String file() { return s.getSound().getPath().toString(); }

		@Override public InputStream open() throws IOException { return Minecraft.getInstance().getResourceManager().getResource(s.getSound().getPath()).getInputStream(); }

		@Override public boolean loops() { return s.isLooping(); }

		@Override public int delay() { return s.getDelay(); }

		@Override public boolean ticks() { return s instanceof TickableSoundInstance; }

		@Override public void tick() { ((TickableSoundInstance) s).tick(); }

		@Override public boolean stopped() { return ((TickableSoundInstance) s).isStopped() || !s.canPlaySound(); }

		@Override public float volume() { return Math.max(0, Math.min(1, s.getVolume())) * Minecraft.getInstance().options.getSoundSourceVolume(s.getSource()); }

		@Override public float pitch() { return Math.max(0.5f, Math.min(2, s.getPitch())); }

		@Override public double x() { return s.getX(); }

		@Override public double y() { return s.getY(); }

		@Override public double z() { return s.getZ(); }

		@Override public boolean relative() { return s.isRelative(); }

		@Override public float range() { return s.getAttenuation() == SoundInstance.Attenuation.NONE ? 0 : Math.max(1, s.getVolume()) * s.getSound().getAttenuationDistance(); }
	}
}
