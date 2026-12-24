package com.epicstudios.epiclauncher.legacy;

import com.epicstudios.epiclauncher.client.rewind.Session;
import com.epicstudios.epiclauncher.client.rewind.SoundTrack;
import java.io.IOException;
import java.io.InputStream;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.sound.Sound;
import net.minecraft.client.sound.SoundCategory;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.client.sound.SoundManager;
import net.minecraft.client.sound.TickableSoundInstance;
import net.minecraft.client.sound.WeightedSoundSet;
import net.minecraft.util.Identifier;

/** Hands Minecraft's sounds to Epic Rewind: all of them to a video, and those of the player's clicks to a recording. */
public final class LegacySounds {
	private LegacySounds() {}

	private static MinecraftClient mc() { return MinecraftClient.getInstance(); }

	/** Called for every sound that starts. True when it goes into a video and must not be heard now. */
	public static boolean take(SoundInstance s) {
		SoundTrack t = SoundTrack.now();
		Session r = t == null ? Session.listening() : null;
		if (t == null && r == null) return false;
		WeightedSoundSet set = mc().getSoundManager().get(s.getIdentifier());
		if (set == null) return t != null;
		SoundCategory c = set.getSoundCategory();
		if (c == SoundCategory.MASTER) return false; // buttons of menus, not of the world
		if (t == null) {
			r.sound(s.getIdentifier().toString(), c.getName(), s.getVolume(), s.getPitch(), s.getX(), s.getY(), s.getZ());
			return false;
		}
		// the music is picked by chance and was not what the player heard
		if (c == SoundCategory.MUSIC) return true;
		Sound file = set.getSound();
		if (file != SoundManager.MISSING_SOUND) t.play(new Playing(s, file, c));
		return true;
	}

	/** Plays a sound that take() stored. */
	static void play(String event, String category, float volume, float pitch, double x, double y, double z) {
		mc().getSoundManager().play(new PositionedSoundInstance(new Identifier(event), volume, pitch, (float) x, (float) y, (float) z));
	}

	private static final class Playing extends SoundTrack.Sound {
		private final SoundInstance s;
		private final Sound file;
		private final SoundCategory category;

		Playing(SoundInstance s, Sound file, SoundCategory category) {
			super(s);
			this.s = s;
			this.file = file;
			this.category = category;
		}

		@Override public String event() { return s.getIdentifier().toString(); }

		@Override public String category() { return category.getName(); }

		@Override public String file() { return file.getIdentifier().toString(); }

		@Override public InputStream open() throws IOException { return mc().getResourceManager().getResource(file.getIdentifier()).getInputStream(); }

		@Override public boolean loops() { return s.isRepeatable(); }

		@Override public int delay() { return s.getRepeatDelay(); }

		@Override public boolean ticks() { return s instanceof TickableSoundInstance; }

		@Override public void tick() { ((TickableSoundInstance) s).tick(); }

		@Override public boolean stopped() { return ((TickableSoundInstance) s).isDone(); }

		// the names of a file's volume and pitch are swapped in these mappings
		@Override public float volume() { return (float) Math.max(0, Math.min(1, s.getVolume() * file.getPitch())) * mc().options.getSoundVolume(category); }

		@Override public float pitch() { return (float) Math.max(0.5, Math.min(2, s.getPitch() * file.getVolume())); }

		@Override public double x() { return s.getX(); }

		@Override public double y() { return s.getY(); }

		@Override public double z() { return s.getZ(); }

		@Override public boolean relative() { return false; }

		@Override public float range() { return s.getAttenuationType() == SoundInstance.AttenuationType.NONE ? 0 : 16 * Math.max(1, s.getVolume()); }
	}
}
