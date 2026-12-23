package com.epicstudios.epiclauncher.platform;

import com.epicstudios.epiclauncher.client.rewind.Rewind;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.blaze3d.systems.RenderSystem;
import java.nio.ByteBuffer;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ConcurrentLinkedQueue;
import org.lwjgl.system.MemoryUtil;

/**
 * Brings finished video frames from the graphics card to the converter threads. They read straight
 * from the memory the card wrote to, and the same few buffers are used again and again; Minecraft's
 * own screenshot code copies every pixel twice on the game thread.
 */
final class Readback {
	private static final Deque<GpuBuffer> FREE = new ArrayDeque<>();
	private static final ConcurrentLinkedQueue<Picture> USED = new ConcurrentLinkedQueue<>();

	private Readback() {}

	static void start(GpuTexture texture, Rewind.Done done) {
		recycle();
		long size = 4L * texture.getWidth(0) * texture.getHeight(0);
		GpuBuffer free = FREE.poll();
		if (free != null && free.size() != size) {
			free.close();
			free = null;
		}
		GpuBuffer b = free != null ? free : RenderSystem.getDevice().createBuffer(() -> "Epic Rewind frame", GpuBuffer.USAGE_MAP_READ | GpuBuffer.USAGE_COPY_DST, size);
		RenderSystem.getDevice().createCommandEncoder().copyTextureToBuffer(texture, b, 0, 0);
		RenderSystem.queueFencedTask(() -> done.picture(new Picture(b)));
	}

	/** Takes back the buffers the converter is done with. Only on the game thread. */
	static void recycle() {
		for (Picture p; (p = USED.poll()) != null;) {
			p.view.close();
			FREE.add(p.buffer);
		}
	}

	static void end() {
		recycle();
		for (GpuBuffer b : FREE) b.close();
		FREE.clear();
	}

	private static final class Picture implements Rewind.Pixels {
		private final GpuBuffer buffer;
		private final GpuBufferSlice.MappedView view;
		private final long address;

		Picture(GpuBuffer buffer) {
			this.buffer = buffer;
			this.view = buffer.map(true, false);
			ByteBuffer data = view.data();
			this.address = MemoryUtil.memAddress(data, 0);
		}

		@Override
		public void read(int first, int[] into, int count) {
			MemoryUtil.memIntBuffer(address + first * 4L, count).get(into, 0, count);
		}

		@Override
		public boolean upsideDown() {
			return true;
		}

		@Override
		public void close() {
			USED.add(this);
		}
	}
}
