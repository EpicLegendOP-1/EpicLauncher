package com.epicstudios.epiclauncher.legacy;

import com.epicstudios.epiclauncher.client.rewind.Rewind;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.IntBuffer;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ConcurrentLinkedQueue;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL21;
import org.lwjgl.opengl.GLContext;

/**
 * Brings finished video frames from the graphics card to the converter threads. The card copies
 * them in the background, and the threads read straight from its memory.
 */
final class Readback {
	private static final Deque<Integer> FREE = new ArrayDeque<Integer>();
	private static final Deque<Picture> WAITING = new ArrayDeque<Picture>();
	private static final ConcurrentLinkedQueue<Picture> USED = new ConcurrentLinkedQueue<Picture>();
	private static int size;

	private Readback() {}

	/** Copies the bound framebuffer. */
	static void start(int width, int height, Rewind.Done done) {
		recycle();
		int bytes = width * height * 4;
		GL11.glPixelStorei(GL11.GL_PACK_ALIGNMENT, 4);
		if (!GLContext.getCapabilities().OpenGL21) {
			ByteBuffer b = BufferUtils.createByteBuffer(bytes);
			GL11.glReadPixels(0, 0, width, height, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, b);
			done.picture(new Picture(0, done, b));
			return;
		}
		if (bytes != size) end();
		size = bytes;
		Integer free = FREE.poll();
		int id = free != null ? free : GL15.glGenBuffers();
		GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, id);
		if (free == null) GL15.glBufferData(GL21.GL_PIXEL_PACK_BUFFER, bytes, GL15.GL_STREAM_READ);
		GL11.glReadPixels(0, 0, width, height, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, 0);
		GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, 0);
		WAITING.add(new Picture(id, done, null));
		// by now the card is done with the one before
		if (WAITING.size() > 1) next();
	}

	/** Hands over the oldest picture. */
	static void next() {
		recycle();
		Picture p = WAITING.poll();
		if (p == null) return;
		GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, p.id);
		ByteBuffer b = GL15.glMapBuffer(GL21.GL_PIXEL_PACK_BUFFER, GL15.GL_READ_ONLY, size, null);
		GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, 0);
		p.data = b.order(ByteOrder.LITTLE_ENDIAN).asIntBuffer();
		p.done.picture(p);
	}

	/** Takes back the buffers the converter is done with. */
	private static void recycle() {
		for (Picture p; (p = USED.poll()) != null;) {
			if (p.id == 0) continue;
			GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, p.id);
			GL15.glUnmapBuffer(GL21.GL_PIXEL_PACK_BUFFER);
			GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, 0);
			FREE.add(p.id);
		}
	}

	static void end() {
		recycle();
		for (Picture p : WAITING) FREE.add(p.id);
		WAITING.clear();
		for (int id : FREE) GL15.glDeleteBuffers(id);
		FREE.clear();
	}

	private static final class Picture implements Rewind.Pixels {
		private final int id;
		private final Rewind.Done done;
		private volatile IntBuffer data;

		Picture(int id, Rewind.Done done, ByteBuffer data) {
			this.id = id;
			this.done = done;
			if (data != null) this.data = data.order(ByteOrder.LITTLE_ENDIAN).asIntBuffer();
		}

		@Override
		public void read(int first, int[] into, int count) {
			IntBuffer b = data.duplicate(); // several threads read at the same time
			b.position(first);
			b.get(into, 0, count);
		}

		@Override public boolean upsideDown() { return true; }

		@Override public void close() { USED.add(this); }
	}
}
