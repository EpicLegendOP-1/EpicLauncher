package com.epicstudios.epiclauncher.legacy;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL15;

/**
 * Block faces of 8x8 columns of chunks lie together in big buffers, so that one command draws all the
 * visible ones. Minecraft itself needs several commands for every chunk section and layer.
 */
public final class Regions {
	private static final int STRIDE = LegacyLayout.STRIDE;
	private static final int PAGE = 24576;

	private Regions() {}

	/** Something that owns faces in a buffer: Minecraft's own buffer of one section and layer. */
	public interface Owner {
		Slice epic$slice();

		void epic$slice(Slice s);
	}

	/** Minecraft's buffer, with the chunk section and layer it is for. */
	public interface Section extends Owner {
		void epic$home(Object chunk, int layer);

		Object epic$chunk();

		int epic$layer();
	}

	/** Where the faces of one section and layer are. */
	public static final class Slice {
		private final Page page;
		private final int first, count;

		private Slice(Page page, int first, int count) {
			this.page = page;
			this.first = first;
			this.count = count;
		}
	}

	private static final class Page {
		private final long key;
		private final int x, y, z, size, id;
		/** Free places: start and length. */
		private final TreeMap<Integer, Integer> free = new TreeMap<Integer, Integer>();
		private IntBuffer firsts = BufferUtils.createIntBuffer(64), counts = BufferUtils.createIntBuffer(64);
		private int end = -1;
		/** Drawn, and ready to be drawn the same way again. */
		private boolean kept;

		private Page(long key, int x, int y, int z, int size) {
			this.key = key;
			this.x = x;
			this.y = y;
			this.z = z;
			this.size = size;
			free.put(0, size);
			id = GL15.glGenBuffers();
			GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, id);
			GL15.glBufferData(GL15.GL_ARRAY_BUFFER, (long) size * STRIDE, GL15.GL_STATIC_DRAW);
		}

		private int take(int n) {
			for (Map.Entry<Integer, Integer> e : free.entrySet()) {
				int at = e.getKey(), len = e.getValue();
				if (len < n) continue;
				free.remove(at);
				if (len > n) free.put(at + n, len - n);
				return at;
			}
			return -1;
		}

		private void give(int at, int n) {
			Map.Entry<Integer, Integer> before = free.lowerEntry(at);
			if (before != null && before.getKey() + before.getValue() == at) {
				at = before.getKey();
				n += before.getValue();
			}
			Integer after = free.remove(at + n);
			free.put(at, after == null ? n : n + after);
		}

		private void add(Slice s) {
			if (s.first == end) { // right behind the last one: draw them in one go
				int i = counts.position() - 1;
				counts.put(i, counts.get(i) + s.count);
			} else {
				if (!firsts.hasRemaining()) {
					firsts = bigger(firsts);
					counts = bigger(counts);
				}
				firsts.put(s.first);
				counts.put(s.count);
			}
			end = s.first + s.count;
		}

		private static IntBuffer bigger(IntBuffer b) {
			b.flip();
			return BufferUtils.createIntBuffer(b.capacity() * 2).put(b);
		}

		private void draw() {
			if (!kept) {
				firsts.flip();
				counts.flip();
			}
			GL11.glPushMatrix();
			GL11.glTranslatef((float) (x - viewX), (float) (y - viewY), (float) (z - viewZ));
			GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, id);
			LegacyLayout.pointers();
			GL14.glMultiDrawArrays(GL11.GL_QUADS, firsts, counts);
			GL11.glPopMatrix();
			kept = true;
		}

		private void clear() {
			firsts.clear();
			counts.clear();
			end = -1;
			kept = false;
		}
	}

	private static final Map<Long, List<Page>> PAGES = new HashMap<Long, List<Page>>();
	private static final List<Page> USED = new ArrayList<Page>();
	private static double viewX, viewY, viewZ;

	public static void view(double x, double y, double z) {
		viewX = x;
		viewY = y;
		viewZ = z;
	}

	/** Moves the faces of the section at these block coordinates to the graphics card. */
	public static void upload(Owner o, int layer, int x, int y, int z, ByteBuffer data, int count) {
		changed();
		Slice old = o.epic$slice();
		o.epic$slice(count == 0 ? null : put(layer, x, y, z, data, count));
		if (old != null) free(old);
	}

	private static Slice put(int layer, int x, int y, int z, ByteBuffer data, int count) {
		int rx = x & ~127, ry = y & ~255, rz = z & ~127;
		float dx = x - rx, dy = y - ry, dz = z - rz;
		for (int i = 0, end = count * STRIDE; i < end; i += STRIDE) {
			data.putFloat(i, data.getFloat(i) + dx);
			data.putFloat(i + 4, data.getFloat(i + 4) + dy);
			data.putFloat(i + 8, data.getFloat(i + 8) + dz);
		}
		long key = (long) (x >> 7 & 0x3FFFFFF) << 34 | (long) (z >> 7 & 0x3FFFFFF) << 8 | (y >> 8 & 15) << 4 | layer;
		List<Page> pages = PAGES.get(key);
		if (pages == null) PAGES.put(key, pages = new ArrayList<Page>());
		Page page = null;
		int at = -1;
		for (Page p : pages) {
			at = p.take(count);
			if (at < 0) continue;
			page = p;
			break;
		}
		if (page == null) {
			pages.add(page = new Page(key, rx, ry, rz, Math.max(count, PAGE)));
			at = page.take(count);
		}
		data.position(0).limit(count * STRIDE);
		GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, page.id);
		GL15.glBufferSubData(GL15.GL_ARRAY_BUFFER, (long) at * STRIDE, data);
		GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
		return new Slice(page, at, count);
	}

	public static void free(Owner o) {
		Slice s = o.epic$slice();
		if (s == null) return;
		changed();
		o.epic$slice(null);
		free(s);
	}

	private static void free(Slice s) {
		Page p = s.page;
		p.give(s.first, s.count);
		if (p.free.firstEntry().getValue() != p.size) return;
		GL15.glDeleteBuffers(p.id);
		List<Page> pages = PAGES.get(p.key);
		pages.remove(p);
		if (pages.isEmpty()) PAGES.remove(p.key);
	}

	/** Collects a section to draw. When the order matters, a change of buffer draws what came before. */
	public static void add(Owner o, boolean ordered) {
		Slice s = o.epic$slice();
		if (s == null) return;
		if (s.page.end < 0) {
			if (ordered) flush();
			USED.add(s.page);
		}
		s.page.add(s);
	}

	/** Draws everything that was added. */
	public static void flush() {
		for (int i = 0; i < USED.size(); i++) {
			USED.get(i).draw();
			USED.get(i).clear();
		}
		USED.clear();
	}

	// ---- the same picture again ----

	/** Goes up when faces change, so that what was kept isn't used any more. */
	private static volatile int version;
	private static final Object[] FROM = new Object[4];
	private static final int[] MADE = new int[4];
	@SuppressWarnings("unchecked")
	private static final List<Page>[] KEPT = new List[4];
	/** The next layer is drawn exactly like in the last frame. */
	public static boolean again;

	/** Called when a section gets other faces or loses them. */
	public static void changed() { version++; }

	/** Before a layer is drawn: `visible` is the list of sections, a new one after every search. */
	public static void choose(int layer, Object visible, boolean may) {
		again = may && FROM[layer] == visible && MADE[layer] == version;
		if (again) return;
		if (KEPT[layer] == null) KEPT[layer] = new ArrayList<Page>();
		for (Page p : KEPT[layer]) p.clear();
		KEPT[layer].clear();
		FROM[layer] = may ? visible : null;
		MADE[layer] = version;
	}

	/** Like flush, for a layer that may be drawn the same way in the next frame. */
	public static void keep(int layer) {
		if (FROM[layer] == null) {
			flush();
			return;
		}
		if (!again) {
			KEPT[layer].addAll(USED);
			USED.clear();
		}
		for (int i = 0; i < KEPT[layer].size(); i++) KEPT[layer].get(i).draw();
		again = false;
	}
}
