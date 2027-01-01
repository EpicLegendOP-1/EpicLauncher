package com.epicstudios.epiclauncher.client.mods;

import com.epicstudios.epiclauncher.client.Game;
import java.util.HashMap;
import java.util.Map;

/**
 * The music and the noises of the emotes. All of it is played with Minecraft's own sounds, mostly note blocks, so nothing has
 * to be downloaded, it gets quieter with distance, and Epic Rewind records it like any other sound.
 */
final class Tune {
	/** A sound's names since Minecraft 1.13, in 1.9 to 1.12, and before. */
	private static final Map<String, String[]> SOUNDS = new HashMap<String, String[]>();

	private static void sound(String id, String since113, String since19, String before) { SOUNDS.put(id, new String[] {since113, since19, before}); }

	private static void note(String id, String since113, String since19, String before) { sound(id, "block.note_block." + since113, "block.note." + since19, "note." + before); }

	static {
		note("harp", "harp", "harp", "harp");
		note("bass", "bass", "bass", "bassattack");
		note("kick", "basedrum", "basedrum", "bd");
		note("snare", "snare", "snare", "snare");
		note("hat", "hat", "hat", "hat");
		note("pling", "pling", "pling", "pling");
		note("bell", "bell", "bell", "harp");
		note("chime", "chime", "chime", "harp");
		note("flute", "flute", "flute", "harp");
		note("guitar", "guitar", "guitar", "bassattack");
		note("xylo", "xylophone", "xylophone", "harp");
		note("bit", "bit", "pling", "pling");
		note("banjo", "banjo", "guitar", "harp");
		sound("anvil", "block.anvil.land", "block.anvil.land", "random.anvil_land");
		sound("scrape", "block.grindstone.use", "item.armor.equip_diamond", "mob.zombie.metal");
		sound("thunder", "entity.lightning_bolt.thunder", "entity.lightning.thunder", "ambient.weather.thunder");
		sound("boom", "entity.generic.explode", "entity.generic.explode", "random.explode");
		sound("level", "entity.player.levelup", "entity.player.levelup", "random.levelup");
		sound("launch", "entity.firework_rocket.launch", "entity.firework.launch", "fireworks.launch");
		sound("twinkle", "entity.firework_rocket.twinkle", "entity.firework.twinkle", "fireworks.twinkle");
		sound("swoosh", "entity.player.attack.sweep", "entity.player.attack.sweep", "mob.bat.takeoff");
		sound("glow", "block.beacon.activate", "item.totem.use", "portal.trigger");
		sound("witch", "entity.witch.ambient", "entity.witch.ambient", "mob.villager.yes");
		sound("land", "entity.generic.small_fall", "entity.generic.small_fall", "game.player.hurt.fall.small");
	}

	/** One instrument: a note or a rest (.) per step, over and over from tick "from" to tick "to". */
	private static final class Track {
		final String[] sound;
		final float volume;
		final int from, to, step;
		/** The pitch of every step, 0 for a rest. */
		final float[] notes;

		Track(String sound, float volume, int from, int to, int step, String notes) {
			this.sound = SOUNDS.get(sound);
			this.volume = volume;
			this.from = from;
			this.to = to;
			this.step = step;
			String[] all = notes.replace("|", " ").trim().split("\\s+");
			this.notes = new float[all.length];
			for (int i = 0; i < all.length; i++) this.notes[i] = pitch(all[i]);
		}

		void play(int t, double[] at, float loud) {
			if (t < from || t >= to || (t - from) % step != 0) return;
			float p = notes[(t - from) / step % notes.length];
			if (p > 0) Game.I.sound(sound[0], sound[1], sound[2], volume * loud, p, at[0], at[1] + 1, at[2]);
		}
	}

	/** "x" is the sound as it is, a number a pitch, and F#3 to F#5 are the notes of a note block. */
	private static float pitch(String note) {
		if (note.equals(".")) return 0;
		if (note.equals("x")) return 1;
		if (Character.isDigit(note.charAt(0))) return Float.parseFloat(note);
		int octave = note.charAt(note.length() - 1) - '0', n = "C D EF G A B".indexOf(note.charAt(0)) + (note.contains("#") ? 1 : 0) + octave * 12 - 42;
		if (n < 0 || n > 24) throw new IllegalArgumentException(note);
		return (float) Math.pow(2, (n - 12) / 12.0);
	}

	private static final Map<String, Track[]> ALL = new HashMap<String, Track[]>();

	private static Track track(String sound, double volume, int from, int to, int step, String notes) { return new Track(sound, (float) volume, from, to, step, notes); }

	private static Track once(String sound, double volume, int at, String pitch) { return track(sound, volume, at, at + 1, 1, pitch); }

	private static void tune(String id, Track... tracks) { ALL.put(id, tracks); }

	static {
		// a cheeky taunt; a hop every 8 ticks
		tune("l",
			track("bit", 0.45, 0, 132, 2, "G4 . G4 . E4 . C4 . | E4 . D4 . C4 . . . | G4 . G4 . E4 . C4 . | D#4 D4 C4 . C4 . . ."),
			track("bass", 0.7, 0, 132, 4, "C4 G3 C4 G3 | A3 G3 C4 . | C4 G3 C4 G3 | G3 A3 C4 ."),
			track("kick", 0.6, 0, 132, 8, "x"), track("snare", 0.3, 4, 132, 8, "x"), track("hat", 0.25, 0, 132, 4, "x"));
		// calm and slow
		tune("meditate",
			track("chime", 0.5, 0, 220, 10, "D4 A4 E5 A4 | B3 F#4 D5 F#4 | G3 D4 B4 D4 | A3 E4 C#5 E4"),
			track("flute", 0.35, 0, 220, 40, "D4 B3 G3 A3"), once("glow", 0.3, 0, "0.7"));
		// a fanfare for the winner; a jump every 16 ticks
		tune("cheer",
			track("pling", 0.5, 0, 132, 2, "C4 . C4 C4 E4 . G4 . | C5 . . G4 C5 . . . | A4 . A4 A4 B4 . G4 . | C5 . E5 . C5 . . ."),
			track("bell", 0.3, 0, 132, 4, "C4 E4 G4 C5 | E4 G4 C5 E5 | F4 A4 D4 G4 | C4 E4 G4 C5"),
			track("bass", 0.7, 0, 132, 8, "C4 C4 C4 G3 | F4 G4 C4 G3"), track("kick", 0.6, 0, 132, 8, "x"), track("snare", 0.35, 4, 132, 8, "x"),
			once("launch", 0.4, 0, "1.2"), once("twinkle", 0.5, 32, "x"), once("twinkle", 0.5, 96, "1.2"));
		// funk; from one side to the other and back in 24 ticks
		tune("groove",
			track("bass", 0.9, 0, 168, 3, "E4 . E4 G4 . E4 A4 B4 | E4 . E4 D4 . B3 D4 . "),
			track("guitar", 0.5, 0, 168, 3, ". . E5 . . . D5 . | . . B4 . . D5 . E5"),
			track("kick", 0.7, 0, 168, 12, "x"), track("snare", 0.4, 6, 168, 12, "x"), track("hat", 0.25, 0, 168, 3, "x x 1.4 x"));
		// a heavy beat; an arm comes out every 24 ticks
		tune("dab",
			track("bass", 1, 0, 134, 3, "F#3 . . F#3 . . A3 . | B3 . . B3 . A3 . ."), track("kick", 0.8, 0, 134, 3, "x . . x . . . . | x . x . . . . ."),
			track("snare", 0.45, 12, 134, 24, "x"), track("hat", 0.25, 0, 134, 3, "x x x 1.4"), track("bell", 0.4, 5, 134, 24, "F#5 C#5"), track("swoosh", 0.35, 4, 134, 24, "1.1 1.3"));
		// the blade hits the ground, three pulls, and then the song of a hero
		tune("sword",
			once("swoosh", 0.7, 2, "0.6"), once("anvil", 0.7, 7, "0.7"), once("boom", 0.25, 7, "1.6"), track("bell", 0.35, 9, 13, 2, "E5 B4"),
			track("bass", 0.7, 20, 60, 5, "F#3 . G3 . | G#3 . A3 A#3"), track("scrape", 0.45, 32, 60, 10, "0.7 0.8 0.95"), track("snare", 0.3, 48, 60, 2, "0.8 0.9 1 1.1 1.2 1.3"),
			once("scrape", 0.6, 60, "1.5"), once("swoosh", 0.8, 62, "1.2"), once("thunder", 0.35, 64, "1.4"), once("glow", 0.7, 64, "1.3"),
			track("pling", 0.6, 68, 172, 3, "A3 . D4 . . D4 E4 F4 | G4 . . F4 E4 . D4 . | A4 . . A4 G4 . F4 G4 | A4 . . . D5 . . . | D5 . ."),
			track("harp", 0.4, 68, 172, 3, "D4 F4 A4 D5 A4 F4 D4 F4 | C4 E4 G4 C5 A#3 D4 F4 A#4 | D4 F4 A4 D5 C4 E4 G4 C5 | D4 F#4 A4 D5 F#5 . . . | D5 . ."),
			track("bass", 0.9, 68, 172, 12, "D4 D4 C4 A#3 D4 C4 D4 D4 D4"), track("kick", 0.8, 68, 172, 12, "x"), track("snare", 0.4, 74, 160, 12, "x"), once("twinkle", 0.6, 140, "x"));
		// it hums deeper and faster until it bursts, and then it floats
		tune("power",
			track("bass", 0.8, 0, 52, 4, "F#3 F#3 G3 G3 A3 A3 B3 B3 C4 D4 E4 F#4 G4"), track("kick", 0.7, 0, 32, 4, "0.6 0.7"), track("kick", 0.8, 32, 52, 2, "0.8 0.9 1 1.1 1.2 1.3 1.4 1.5 1.6 1.7"),
			track("bit", 0.3, 8, 52, 2, "F#3 A3 C4 D#4 F#4 A4 C5 D#5 | G3 A#3 C#4 E4 G4 A#4 C#5 E5 | F#4 A4 C5 D#5 F#5 F#5"), once("glow", 0.6, 2, "0.6"),
			once("boom", 0.6, 52, "0.9"), once("thunder", 0.4, 53, "1.2"), once("launch", 0.6, 53, "0.7"),
			track("pling", 0.55, 60, 148, 4, "E4 . G4 B4 . A4 G4 . | D5 . B4 A4 . G4 A4 . | E5 . D5 B4 . . . ."),
			track("chime", 0.35, 60, 148, 4, "E4 B4 E5 B4 C4 G4 C5 G4 | G3 D4 G4 D4 D4 A4 D5 A4"), track("bass", 0.9, 60, 148, 8, "E4 E4 C4 C4 G3 G3 D4 D4"),
			track("kick", 0.7, 60, 148, 8, "x"), track("snare", 0.4, 64, 148, 16, "x"), once("swoosh", 0.5, 148, "0.7"), once("land", 0.8, 157, "0.8"));
		// a rock riff; the big swing comes at tick 44 of every 64
		tune("guitar",
			track("guitar", 1, 0, 156, 2, "E4 E4 . E4 G4 . E4 . | A4 . G4 . E4 . D4 . | E4 E4 . E4 G4 . B4 . | A4 G4 E4 . . . . ."),
			track("bit", 0.3, 0, 156, 2, "E4 E4 . E4 G4 . E4 . | A4 . G4 . E4 . D4 . | E4 E4 . E4 G4 . B4 . | D5 B4 A4 G4 E5 . E5 ."),
			track("bass", 0.9, 0, 156, 4, "E4 E4 E4 E4 | C4 C4 D4 D4"), track("kick", 0.8, 0, 156, 8, "x"), track("snare", 0.5, 4, 156, 8, "x"), track("hat", 0.3, 0, 156, 2, "1.3 x"),
			track("boom", 0.2, 52, 156, 64, "1.7"));
		// up at tick 8 of every 40, down at tick 20
		tune("flip",
			track("snare", 0.3, 0, 120, 2, "0.8 1 1.2 1.4 . . . . . . | . . . . . . . . . ."), track("swoosh", 0.8, 8, 120, 40, "1.1 1.25 1.4"),
			track("flute", 0.5, 8, 120, 2, "C4 D4 E4 G4 A4 C5 . . . . | . . . . . . . . . ."), track("land", 0.9, 20, 120, 40, "x"), track("kick", 0.9, 20, 120, 40, "x"),
			track("pling", 0.55, 23, 120, 2, "C4 E4 G4 C5 . G4 C5 . . . | . . . . . . . . . ."), track("bell", 0.4, 23, 120, 4, "C4 G4 C5 E5 . | . . . . ."), track("twinkle", 0.35, 27, 120, 40, "1.2"));
		// a breakbeat
		tune("headspin",
			once("swoosh", 0.6, 4, "0.9"), track("kick", 0.9, 12, 116, 2, "x . . . x . . . | . . x . . x . ."), track("snare", 0.5, 20, 116, 16, "x"), track("hat", 0.3, 12, 116, 2, "x 1.4 x x"),
			track("bass", 1, 12, 116, 2, "A3 . . A3 . . C4 . | D4 . . D4 . C4 . . | A3 . . A3 . . G3 . | A3 . . . . . . ."),
			track("bit", 0.35, 12, 116, 2, ". . A4 . . C5 . . | . . D5 . C5 . A4 . | . . A4 . . C5 . E5 | . . . . D5 C5 A4 ."), once("swoosh", 0.6, 116, "0.7"), once("land", 0.9, 126, "x"));
		// quick and jolly; a kick every 8 ticks
		tune("kick",
			track("banjo", 0.6, 0, 134, 2, "A4 . E4 . A4 . E4 . | A4 G4 F4 E4 D4 . . . | G4 . D4 . G4 . D4 . | G4 F4 E4 D4 C4 . E4 ."),
			track("bass", 0.8, 0, 134, 8, "A3 D4 G3 C4"), track("guitar", 0.5, 4, 134, 8, "A4 D5 G4 C5"), track("kick", 0.6, 0, 134, 8, "x"), track("snare", 0.35, 4, 134, 8, "x"), track("hat", 0.25, 2, 134, 4, "1.3"));
		// beeps, one move every 8 ticks
		tune("robot",
			track("bit", 0.5, 0, 156, 2, "C4 C5 . . G4 . . . | D#4 D#5 . . A#4 . . . | F4 F5 . . C5 . F4 . | G4 . G4 . G3 . . ."),
			track("bass", 0.8, 0, 156, 8, "C4 D#4 F4 G3"), track("scrape", 0.12, 0, 156, 8, "1.8 2"), track("kick", 0.7, 0, 156, 8, "x"), track("hat", 0.3, 4, 156, 8, "1.6"));
		// ha ha ha
		tune("laugh",
			once("witch", 0.6, 0, "1.5"), once("witch", 0.6, 54, "1.7"), once("witch", 0.5, 92, "1.4"),
			track("xylo", 0.5, 0, 114, 3, "G4 G4 E4 E4 C4 . . . | A4 A4 F4 F4 D4 . . . | B4 B4 G4 G4 E4 E4 C4 ."),
			track("bass", 0.6, 0, 114, 12, "C4 G3 D4 A3 G3 C4"), track("snare", 0.35, 60, 92, 6, "1.5"));
		// hands together every 8 ticks
		tune("clap",
			track("snare", 0.6, 4, 116, 8, "1.7"), track("hat", 0.5, 4, 116, 8, "0.8"), track("kick", 0.6, 0, 116, 8, "x"),
			track("harp", 0.55, 0, 116, 4, "G4 . G4 A4 | B4 . G4 . | C5 . B4 A4 | G4 . . ."), track("bass", 0.7, 0, 116, 8, "G3 D4 G3 D4 | C4 C4 G3 D4"),
			track("snare", 0.35, 64, 116, 8, "1.9"), once("twinkle", 0.4, 68, "1.2"));
		// a friendly hello
		tune("wave",
			track("bell", 0.45, 0, 92, 3, "G4 . B4 D5 . . B4 . | C5 . B4 A4 . . . . | G4 . B4 D5 . E5 D5 . | B4 . G4 . . . . ."),
			track("harp", 0.5, 0, 92, 6, "G3 D4 G4 D4 | A3 E4 F#4 D4 | G3 D4 G4 D4 | G3 D4 G4 ."), track("hat", 0.2, 3, 92, 6, "x"));
		// it grows and hums higher and higher, flies up at tick 111 and bursts at tick 124
		tune("orb",
			once("glow", 0.5, 4, "0.8"), track("chime", 0.45, 20, 100, 4, "B3 F#4 B4 D5 | A3 E4 A4 C#5 | G3 D4 G4 B4 | A3 E4 C#5 E5 | B3 F#4 D5 F#5"),
			track("bass", 0.8, 20, 100, 8, "B3 B3 A3 A3 G3 G3 A3 A3 B3 B3"), track("bit", 0.25, 60, 110, 2, "B3 D4 F#4 B4 | C4 D#4 G4 C5 | C#4 E4 G#4 C#5 | D4 F4 A4 D5 | D#4 F#4 A#4 D#5 | F#5 F#5 F#5 F#5 F#5"),
			track("kick", 0.7, 60, 100, 8, "x"), track("kick", 0.8, 100, 112, 2, "1 1.2 1.4 1.6 1.8 2"), once("launch", 0.8, 111, "0.8"), once("boom", 0.5, 124, "1.2"), once("twinkle", 0.9, 126, "x"), once("twinkle", 0.6, 134, "1.3"),
			track("pling", 0.5, 126, 158, 4, "B4 D5 F#5 . D5 F#5 . ."));
		// cool and easy; the other shoulder every 30 ticks
		tune("brush",
			track("bass", 0.9, 0, 116, 5, "E4 . . E4 . D4 | B3 . . B3 . D4"), track("snare", 0.3, 10, 116, 20, "x"), track("kick", 0.7, 0, 116, 20, "x"), track("hat", 0.3, 0, 116, 5, "x 1.4"),
			track("flute", 0.4, 0, 116, 5, "E5 . D5 B4 . . | . B4 D5 . E5 ."), track("swoosh", 0.2, 8, 116, 30, "1.8 1.9"));
		// one step every 8 ticks
		tune("moonwalk",
			track("bass", 0.95, 0, 156, 4, "F#3 C#4 E4 F#4 | E4 C#4 B3 C#4"), track("kick", 0.8, 0, 156, 16, "x"), track("snare", 0.5, 8, 156, 16, "x"), track("hat", 0.3, 0, 156, 4, "x 1.3"),
			track("bit", 0.3, 0, 156, 8, "F#4 . A4 . | G#4 . A4 B4"), track("swoosh", 0.12, 4, 156, 8, "1.9 2"));
		// teeth that chatter
		tune("shiver",
			track("xylo", 0.35, 0, 116, 2, "1.7 1.8 1.7 1.8 . 1.7 1.8 . | 1.8 1.7 1.8 . 1.7 1.8 . ."), track("chime", 0.35, 0, 116, 12, "F#5 D5 B4 D5 F#5 C#5 B4 A4"), track("flute", 0.25, 0, 116, 24, "B3 A3 G3 F#3"));
		// quiet steps
		tune("sneak",
			track("bass", 0.8, 0, 136, 6, "D4 . F4 . G#4 . A4 . | G#4 . F4 . D4 . C#4 ."), track("xylo", 0.35, 3, 136, 6, ". D5 . . . F5 . . | . D5 . . . C#5 . ."), track("hat", 0.25, 9, 136, 18, "0.8"));
		// a short signal for a soldier
		tune("salute",
			once("land", 0.9, 8, "0.8"), track("snare", 0.45, 0, 84, 4, "x . x x | x . x . | x x x . | x . . ."),
			track("pling", 0.5, 14, 84, 4, "G3 . C4 . | E4 . C4 E4 | G4 . . . | E4 C4 . ."), track("bass", 0.6, 14, 84, 16, "C4 C4 G3 C4"));
	}

	/** Plays what the emote sounds like at tick t. at: the player's feet. */
	static void play(Emote e, int t, double[] at, float loud) {
		Track[] tracks = loud > 0 ? ALL.get(e.id) : null;
		if (tracks != null) for (Track n : tracks) n.play(t, at, loud);
	}

	private Tune() {}
}
