package com.epicstudios.epiclauncher.legacy;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import net.minecraft.client.render.ModelBox;
import net.minecraft.client.render.model.ModelPart;
import net.minecraft.client.util.TexturedQuad;
import net.minecraft.client.util.math.TexturePosition;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;

/**
 * Draws the parts of a player, a piece of armor or a mob together. Minecraft tells the graphics driver about the place
 * and turn of every arm, leg and head with up to ten commands each; here the corners are turned first and sent at once.
 */
public final class Shapes {
	/** Numbers per corner: position, texture, normal. */
	private static final int SIZE = 8, STRIDE = SIZE * 4, ROOM = 4096 * SIZE;
	private static final ByteBuffer BYTES = BufferUtils.createByteBuffer(ROOM * 4);
	private static final FloatBuffer PLACE = at(0), TEXTURE = at(12), NORMAL = at(20);
	private static final float[] OUT = new float[ROOM];
	private static int used;

	private Shapes() {}

	/** A model part that remembers its corners. */
	public interface Part {
		/** Null if something about the part is unusual and Minecraft must draw it. */
		float[] epic$corners(float scale);
	}

	/** The faces of a box of a model. */
	public interface Box {
		TexturedQuad[] epic$faces();
	}

	private static FloatBuffer at(int offset) {
		BYTES.position(offset);
		FloatBuffer f = BYTES.slice().order(BYTES.order()).asFloatBuffer();
		BYTES.position(0);
		return f;
	}

	/** Collects the corners of all boxes like Minecraft draws them, or returns null for boxes made by other mods. */
	public static float[] corners(ModelPart part, float scale) {
		float[] all = new float[part.cuboids.size() * 24 * SIZE];
		int n = 0;
		for (ModelBox box : part.cuboids) {
			if (box.getClass() != ModelBox.class) return null;
			TexturedQuad[] faces = ((Box) box).epic$faces();
			if (faces.length != 6) return null;
			for (TexturedQuad q : faces) {
				if (q.getClass() != TexturedQuad.class || q.positions.length != 4) return null;
				Vec3d a = q.positions[1].position.reverseSubtract(q.positions[0].position), b = q.positions[1].position.reverseSubtract(q.positions[2].position);
				Vec3d normal = b.crossProduct(a).normalize();
				for (TexturePosition p : q.positions) {
					all[n++] = (float) (p.position.x * scale);
					all[n++] = (float) (p.position.y * scale);
					all[n++] = (float) (p.position.z * scale);
					all[n++] = p.u;
					all[n++] = p.v;
					all[n++] = (float) normal.x;
					all[n++] = (float) normal.y;
					all[n++] = (float) normal.z;
				}
			}
		}
		return all;
	}

	/** Adds a part to what is drawn next, or draws everything so far and lets Minecraft draw this one. */
	public static void add(ModelPart part, float scale) {
		if (part.hide || !part.visible) return;
		if (Speed.on() && put(part, scale)) return;
		flush();
		pieces += 2; // not all of it is in one piece here
		part.render(scale);
	}

	private static boolean put(ModelPart p, float scale) {
		float[] in = ((Part) p).epic$corners(scale);
		if (in == null || p.modelList != null) return false;
		if (used + in.length > ROOM) {
			flush();
			if (in.length > ROOM) return false;
		}
		float tx = p.offsetX + p.pivotX * scale, ty = p.offsetY + p.pivotY * scale, tz = p.offsetZ + p.pivotZ * scale;
		float a = 1, b = 0, c = 0, d = 0, e = 1, f = 0, g = 0, h = 0, i = 1;
		if (p.posX != 0 || p.posY != 0 || p.posZ != 0) { // around z, then y, then x, like Minecraft
			float sx = MathHelper.sin(p.posX), cx = MathHelper.cos(p.posX), sy = MathHelper.sin(p.posY), cy = MathHelper.cos(p.posY), sz = MathHelper.sin(p.posZ), cz = MathHelper.cos(p.posZ);
			a = cz * cy;
			b = cz * sy * sx - sz * cx;
			c = cz * sy * cx + sz * sx;
			d = sz * cy;
			e = sz * sy * sx + cz * cx;
			f = sz * sy * cx - cz * sx;
			g = -sy;
			h = cy * sx;
			i = cy * cx;
		}
		float[] out = OUT;
		int n = used;
		for (int k = 0; k < in.length; k += SIZE, n += SIZE) {
			float x = in[k], y = in[k + 1], z = in[k + 2];
			out[n] = a * x + b * y + c * z + tx;
			out[n + 1] = d * x + e * y + f * z + ty;
			out[n + 2] = g * x + h * y + i * z + tz;
			out[n + 3] = in[k + 3];
			out[n + 4] = in[k + 4];
			x = in[k + 5];
			y = in[k + 6];
			z = in[k + 7];
			out[n + 5] = a * x + b * y + c * z;
			out[n + 6] = d * x + e * y + f * z;
			out[n + 7] = g * x + h * y + i * z;
		}
		used = n;
		return true;
	}

	/** Draws what was added; needed before the place, colour or picture changes. */
	public static void flush() {
		if (used == 0) return;
		PLACE.clear();
		PLACE.put(OUT, 0, used).flip();
		GL11.glVertexPointer(3, STRIDE, PLACE);
		GL11.glTexCoordPointer(2, STRIDE, TEXTURE);
		GL11.glNormalPointer(STRIDE, NORMAL);
		draw(last = used / SIZE);
		pieces++;
		stored = false;
		used = 0;
	}

	private static void draw(int corners) {
		GL11.glEnableClientState(GL11.GL_VERTEX_ARRAY);
		GL11.glEnableClientState(GL11.GL_TEXTURE_COORD_ARRAY);
		GL11.glEnableClientState(GL11.GL_NORMAL_ARRAY);
		GL11.glDrawArrays(GL11.GL_QUADS, 0, corners);
		GL11.glDisableClientState(GL11.GL_VERTEX_ARRAY);
		GL11.glDisableClientState(GL11.GL_TEXTURE_COORD_ARRAY);
		GL11.glDisableClientState(GL11.GL_NORMAL_ARRAY);
	}

	// ---- the same model again ----

	/** How many pieces the last model was drawn in, and the corners of the last one. */
	private static int pieces, last, buffer;
	/** The last piece is in the buffer on the graphics card. */
	private static boolean stored;

	/** Before a model that may be drawn again. */
	public static void mark() { pieces = 0; }

	/**
	 * Draws the model since mark() once more, for the two layers of shine on enchanted armor: nothing is worked out
	 * again, and the corners are sent only once for both. False if it wasn't drawn in one piece.
	 */
	public static boolean again() {
		if (pieces != 1 || !Speed.wantsRegions()) return false;
		if (buffer == 0) buffer = GL15.glGenBuffers();
		GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, buffer);
		if (!stored) {
			BYTES.limit(last * STRIDE);
			GL15.glBufferData(GL15.GL_ARRAY_BUFFER, BYTES, GL15.GL_STREAM_DRAW);
			BYTES.clear();
			stored = true;
		}
		GL11.glVertexPointer(3, GL11.GL_FLOAT, STRIDE, 0);
		GL11.glTexCoordPointer(2, GL11.GL_FLOAT, STRIDE, 12);
		GL11.glNormalPointer(GL11.GL_FLOAT, STRIDE, 20);
		GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
		draw(last);
		return true;
	}
}
