package com.epicstudios.epiclauncher.legacy;

import com.epicstudios.epiclauncher.legacy.mixin.TessellatorAccessor;
import com.mojang.blaze3d.platform.GLX;
import java.nio.ByteBuffer;
import net.minecraft.client.render.Tessellator;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;

/** Chunk sections of 1.7.10 in the big buffers of Regions. */
public final class Sections {
	/** True when the list of sections with something in them may be out of date. */
	public static boolean changed = true;
	private static ByteBuffer bytes = BufferUtils.createByteBuffer(1 << 20);

	private Sections() {}

	/** A chunk section of the game, which has two layers. */
	public interface Holder {
		Part epic$part(int layer);
	}

	public static final class Part implements Regions.Owner {
		private Regions.Slice slice;

		@Override public Regions.Slice epic$slice() { return slice; }

		@Override public void epic$slice(Regions.Slice s) { slice = s; }
	}

	/** Takes the faces the game just built instead of letting it draw them into a display list. */
	public static void upload(Tessellator t, Part to, int layer, int x, int y, int z) {
		TessellatorAccessor a = (TessellatorAccessor) t;
		int count = a.epic$count(), size = count * LegacyLayout.STRIDE;
		if (bytes.capacity() < size) bytes = BufferUtils.createByteBuffer(size * 2);
		bytes.clear();
		bytes.asIntBuffer().put(a.epic$array(), 0, size / 4);
		Regions.upload(to, layer, x, y, z, bytes, count);
		a.epic$drawing(false);
		a.epic$reset();
	}

	public static void begin() { states(true); }

	public static void end() {
		GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
		states(false);
		GL11.glColor4f(1, 1, 1, 1);
	}

	private static void states(boolean on) {
		state(GL11.GL_VERTEX_ARRAY, on);
		state(GL11.GL_COLOR_ARRAY, on);
		state(GL11.GL_TEXTURE_COORD_ARRAY, on);
		GLX.gl13ClientActiveTexture(GLX.lightmapTextureUnit);
		state(GL11.GL_TEXTURE_COORD_ARRAY, on);
		GLX.gl13ClientActiveTexture(GLX.textureUnit);
	}

	private static void state(int what, boolean on) {
		if (on) GL11.glEnableClientState(what);
		else GL11.glDisableClientState(what);
	}
}
