package com.epicstudios.epiclauncher.legacy;

import com.mojang.blaze3d.platform.GlStateManager;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.util.Arrays;
import net.minecraft.client.texture.TextureManager;
import net.minecraft.util.Identifier;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

/** Draws a whole text at once. Minecraft sends every letter, and each corner of it, to the graphics driver on its own. */
public final class Letters {
	/** Numbers per corner: position, texture, colour. */
	private static final int SIZE = 6, STRIDE = SIZE * 4, ROOM = 2048 * SIZE;
	private static final ByteBuffer BYTES = BufferUtils.createByteBuffer(ROOM * 4);
	private static final IntBuffer ALL = at(0).asIntBuffer();
	private static final FloatBuffer PLACE = at(0).asFloatBuffer(), TEXTURE = at(12).asFloatBuffer();
	private static final ByteBuffer COLOUR = at(20);
	private static final int[] OUT = new int[ROOM];
	private static int used, corner, depth, colour;
	private static float u, v, r, g, b, a;
	private static Identifier picture;

	private Letters() {}

	private static ByteBuffer at(int offset) {
		BYTES.position(offset);
		ByteBuffer s = BYTES.slice().order(BYTES.order());
		BYTES.position(0);
		return s;
	}

	/** Texts are drawn together until as many `end`s. */
	public static void begin() {
		if (depth == 0 && !Speed.on()) return;
		if (depth++ == 0) {
			used = corner = 0;
			picture = null;
		}
	}

	public static void end() {
		if (depth == 0 || --depth > 0) return;
		depth = 1;
		flush();
		depth = 0;
	}

	/** After an error in the middle of a text. */
	static void reset() { depth = 0; }

	public static boolean on() { return depth > 0; }

	public static void colour(float red, float green, float blue, float alpha) {
		if (depth == 0) {
			GlStateManager.color(red, green, blue, alpha);
			return;
		}
		r = red;
		g = green;
		b = blue;
		a = alpha;
		int x = Math.round(red * 255), y = Math.round(green * 255), z = Math.round(blue * 255), w = Math.round(alpha * 255);
		colour = ByteOrder.nativeOrder() == ByteOrder.LITTLE_ENDIAN ? w << 24 | z << 16 | y << 8 | x : x << 24 | y << 16 | z << 8 | w;
	}

	public static void picture(TextureManager textures, Identifier id) {
		if (depth > 0) {
			if (id == picture) return;
			flush();
			picture = id;
		}
		textures.bindTexture(id);
	}

	/** Something else changed the picture. */
	public static void forget() { picture = null; }

	public static void texture(float x, float y) {
		u = x;
		v = y;
	}

	/** Corners come as left top, left bottom, right top, right bottom; a face needs them in a circle. */
	public static void corner(float x, float y) {
		int n = used + (corner < 2 ? corner : 5 - corner) * SIZE;
		OUT[n] = Float.floatToRawIntBits(x);
		OUT[n + 1] = Float.floatToRawIntBits(y);
		OUT[n + 2] = 0;
		OUT[n + 3] = Float.floatToRawIntBits(u);
		OUT[n + 4] = Float.floatToRawIntBits(v);
		OUT[n + 5] = colour;
		if (++corner < 4) return;
		corner = 0;
		used += 4 * SIZE;
		if (used == ROOM) flush();
	}

	/** Draws the letters so far and sets the colour that Minecraft would have now. */
	public static void flush() {
		if (depth == 0) return;
		if (used > 0) {
			ALL.clear();
			ALL.put(OUT, 0, used);
			GL11.glVertexPointer(3, STRIDE, PLACE);
			GL11.glTexCoordPointer(2, STRIDE, TEXTURE);
			GL11.glColorPointer(4, true, STRIDE, COLOUR);
			GL11.glEnableClientState(GL11.GL_VERTEX_ARRAY);
			GL11.glEnableClientState(GL11.GL_TEXTURE_COORD_ARRAY);
			GL11.glEnableClientState(GL11.GL_COLOR_ARRAY);
			GL11.glDrawArrays(GL11.GL_QUADS, 0, used / SIZE);
			GL11.glDisableClientState(GL11.GL_VERTEX_ARRAY);
			GL11.glDisableClientState(GL11.GL_TEXTURE_COORD_ARRAY);
			GL11.glDisableClientState(GL11.GL_COLOR_ARRAY);
			used = 0;
			GlStateManager.clearColor();
		}
		GlStateManager.color(r, g, b, a);
	}

	// ---- where a letter is in the font ----

	private static String font;
	private static short[] places;

	/** The same as s.indexOf(c), which looks through 256 letters, up to three times for each one drawn. */
	public static int find(String s, int c) {
		if (s != font) {
			if (s.length() != 256 || c > 65535) return s.indexOf(c);
			short[] p = new short[65536];
			Arrays.fill(p, (short) -1);
			for (int i = 255; i >= 0; i--) p[s.charAt(i)] = (short) i;
			places = p;
			font = s;
		}
		return places[c];
	}
}
