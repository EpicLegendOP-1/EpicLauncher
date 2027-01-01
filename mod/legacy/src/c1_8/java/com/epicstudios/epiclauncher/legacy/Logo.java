package com.epicstudios.epiclauncher.legacy;

import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.client.mods.EpicLogo;
import com.epicstudios.epiclauncher.client.mods.Rank;
import com.mojang.blaze3d.platform.GlStateManager;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.IntFunction;
import net.minecraft.text.LiteralText;
import net.minecraft.text.Text;
import org.lwjgl.opengl.GL11;

/** Draws the Epic Client logo in the middle of a text, and the ranks in any color. */
public final class Logo {
	/**
	 * Minecraft's own codes only know 16 colors, so these letters, which draw nothing, change the color of what follows.
	 * When all are taken, the oldest gets a new color. A text is made again for every frame, so nothing old is on the screen.
	 */
	private static final char FIRST = '\uEC00';
	private static final int RING = 256;
	/** After those, letters for the chat, where a text is made once and stays. They belong to one color, or to one letter of a glint. */
	private static final int CHAT = 512;
	private static final int[] COLORS = new int[RING + CHAT];
	private static int taken, takenInChat;

	private Logo() {}

	public static boolean isColor(char c) { return c >= FIRST && c < FIRST + COLORS.length; }

	/** Like Minecraft's own colors, a shadow has a quarter of the brightness. */
	public static void color(char c, boolean shadow, float alpha) {
		int rgb = COLORS[c - FIRST];
		if (shadow) rgb = (rgb & 0xFCFCFC) >> 2;
		Letters.colour((rgb >> 16) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f, alpha);
	}

	private static char color(int rgb) {
		for (int i = Math.min(taken, RING) - 1; i >= 0; i--) if (COLORS[i] == rgb) return (char) (FIRST + i);
		int i = taken++ % RING;
		if (taken == 2 * RING) taken = RING;
		COLORS[i] = rgb;
		return (char) (FIRST + i);
	}

	/** "red" to "blue" is the color the rest of the text goes on with. The font sets its picture again for every letter. */
	public static void draw(float x, float y, float alpha, float red, float green, float blue) {
		if (!Tex.bind(EpicLogo.PICTURE)) return;
		GlStateManager.enableBlend();
		GlStateManager.color(1, 1, 1, alpha);
		float r = x + EpicLogo.SIZE, t = y - 1, b = t + EpicLogo.SIZE;
		GL11.glBegin(GL11.GL_TRIANGLE_STRIP);
		GL11.glTexCoord2f(0, 0);
		GL11.glVertex3f(x, t, 0);
		GL11.glTexCoord2f(0, 1);
		GL11.glVertex3f(x, b, 0);
		GL11.glTexCoord2f(1, 0);
		GL11.glVertex3f(r, t, 0);
		GL11.glTexCoord2f(1, 1);
		GL11.glVertex3f(r, b, 0);
		GL11.glEnd();
		GlStateManager.color(red, green, blue, alpha);
	}

	/** The name with the logo in front of it, and the player's rank if they have one, which colors the name too. */
	public static String before(String name, UUID player, String plain) {
		Rank rank = Modules.LOGO.rank(player);
		if (rank == null) return EpicLogo.SIGN + name;
		IntFunction<Character> colors = i -> color(rank.colorAt(i, plain));
		int at = Modules.LOGO.nameIn(name, plain);
		if (at < 0) return tag(rank, colors) + name; // the name has its usual color
		return tag(rank, colors) + name.substring(0, at) + colored(rank, plain, rank.glintsName() ? colors : i -> color(rank.color)) + "\u00a7r" + EpicLogo.codes(name, at) + name.substring(at + plain.length());
	}

	/** A chat message, with the logo and the rank in front of the name of the player who wrote it, if they have a rank. */
	public static Text chat(Text message) {
		StringBuilder whole = new StringBuilder();
		for (Object part : message) whole.append(((Text) part).computeValue());
		EpicLogo.Writer w = Modules.LOGO.writer(whole.toString());
		if (w == null) return message;
		IntFunction<Character> colors;
		if (w.rank.glints) {
			InChat c = (InChat) Modules.LOGO.moving(w, () -> new InChat(w.rank.letters(w.name)));
			colors = i -> (char) (FIRST + RING + c.first + i);
		} else {
			char c = inChat(w.rank.color);
			colors = i -> c;
		}
		Text all = new LiteralText("");
		int done = 0;
		for (Object o : message) {
			Text part = (Text) o;
			String s = part.computeValue();
			int start = w.at - done, to = Math.min(s.length(), start + w.name.length());
			done += s.length();
			if (start < 0 || start >= s.length() || to - start < w.name.length()) { // also a name in two parts, which no server does
				all.append(new LiteralText(s).setStyle(part.getStyle().deepCopy()));
				continue;
			}
			String name = w.colored ? colored(w.rank, w.name, w.rank.glints && !w.rank.glintsName() ? i -> inChat(w.rank.color) : colors) : EpicLogo.codes(s, start) + w.name;
			if (start > 0) all.append(new LiteralText(s.substring(0, start)).setStyle(part.getStyle().deepCopy()));
			all.append(new LiteralText(tag(w.rank, colors)));
			all.append(new LiteralText(name).setStyle(part.getStyle().deepCopy()));
			if (to < s.length()) all.append(new LiteralText(EpicLogo.codes(s, to) + s.substring(to)).setStyle(part.getStyle().deepCopy()));
		}
		return all;
	}

	/** The colors of a glint in the chat, which change while they are on the screen. */
	private static final class InChat implements EpicLogo.Colors {
		final int first;

		InChat(int n) { first = take(n); }

		@Override public void set(int letter, int rgb) { COLORS[RING + first + letter] = rgb; }
	}

	/** So many letters in a row for the chat. When all are taken, the oldest messages lose theirs. */
	private static int take(int n) {
		if (takenInChat + n > CHAT) {
			takenInChat = 0;
			PLAIN.clear();
		}
		int first = takenInChat;
		takenInChat += n;
		return first;
	}

	/** The letters for colors that don't move. */
	private static final Map<Integer, Character> PLAIN = new HashMap<Integer, Character>();

	private static char inChat(int rgb) {
		Character c = PLAIN.get(rgb);
		if (c == null) {
			int i = RING + take(1);
			COLORS[i] = rgb;
			PLAIN.put(rgb, c = (char) (FIRST + i));
		}
		return c;
	}

	/** The logo and the rank, with a space behind them. */
	private static String tag(Rank rank, IntFunction<Character> colors) {
		StringBuilder s = new StringBuilder().append(EpicLogo.SIGN);
		for (int i = 0; i < rank.name.length(); i++) {
			if (i == 0 || rank.glints) s.append(colors.apply(i));
			s.append(rank.name.charAt(i));
		}
		return s.append("\u00a7r ").toString();
	}

	private static String colored(Rank rank, String name, IntFunction<Character> colors) {
		StringBuilder s = new StringBuilder();
		for (int i = 0; i < name.length(); i++) {
			if (i == 0 || rank.glintsName()) s.append(colors.apply(rank.name.length() + 1 + i));
			s.append(name.charAt(i));
		}
		return s.toString();
	}
}
