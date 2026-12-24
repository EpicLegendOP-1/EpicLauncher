package com.epicstudios.epiclauncher.legacy;

import java.lang.reflect.Constructor;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.render.CameraView;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.world.BuiltChunk;
import net.minecraft.client.world.ChunkAssemblyHelper;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

/**
 * Finds the chunk sections the player can see. It gives the same list as Minecraft's own search, which runs in
 * every frame while the player moves or turns, but works with numbers instead of making thousands of objects.
 */
public final class Sight {
	private static final Direction[] SIDES = Direction.values(); // down, up, north, south, west, east: opposites differ in the last bit
	private static final int[] DX = {0, 0, 0, 0, -1, 1}, DY = {-1, 1, 0, 0, 0, 0}, DZ = {0, 0, -1, 1, 0, 0};
	/** Minecraft's private class for one entry of the list. */
	private static Constructor<?> maker;

	private final WorldRenderer renderer;
	private final BuiltChunk[] chunks;
	private final int distance, size;
	/** One entry per section, used again in every search. */
	private final Object[] entries;
	private final int[] seen, queue, cx, cy, cz, from, went;
	private int search, end;

	private Sight(WorldRenderer renderer, BuiltChunk[] chunks, int distance) {
		this.renderer = renderer;
		this.chunks = chunks;
		this.distance = distance;
		size = distance * 2 + 1;
		int n = chunks.length;
		entries = new Object[n];
		seen = new int[n];
		queue = new int[n];
		cx = new int[n];
		cy = new int[n];
		cz = new int[n];
		from = new int[n];
		went = new int[n];
	}

	/** The old one if it still fits, or null if it can't work here; `example` is any entry Minecraft made. */
	public static Sight of(Sight old, WorldRenderer renderer, BuiltChunk[] chunks, int distance, List<?> example) {
		if (old != null && old.chunks == chunks && old.distance == distance) return old;
		if (chunks.length != (distance * 2 + 1) * (distance * 2 + 1) * 16) return null;
		if (maker == null) {
			if (example.isEmpty()) return null;
			for (Constructor<?> c : example.get(0).getClass().getDeclaredConstructors()) {
				Class<?>[] p = c.getParameterTypes();
				if (p.length != 4 || p[1] != BuiltChunk.class || p[2] != Direction.class || p[3] != int.class) continue;
				c.setAccessible(true);
				maker = c;
			}
			if (maker == null) return null;
		}
		return new Sight(renderer, chunks, distance);
	}

	private int index(int x, int y, int z) { return (Math.floorMod(z, size) * 16 + y) * size + Math.floorMod(x, size); }

	private Object entry(int i) {
		Object e = entries[i];
		if (e != null) return e;
		try {
			return entries[i] = maker.newInstance(renderer, chunks[i], null, 0);
		} catch (ReflectiveOperationException x) {
			throw new IllegalStateException(x);
		}
	}

	private void visit(int i, int x, int y, int z, int side, int ways) {
		queue[end] = i;
		cx[end] = x;
		cy[end] = y;
		cz[end] = z;
		from[end] = side;
		went[end++] = ways;
	}

	/**
	 * eye: the block the camera is in; home: the corner of its section.
	 * open: bits of the sides the camera can look out of; walls: whether closed sections hide what is behind them.
	 */
	public List<Object> look(BlockPos eye, BlockPos home, CameraView view, int open, boolean walls, boolean spectator) {
		search++;
		end = 0;
		int hx = home.getX() >> 4, hz = home.getZ() >> 4, ey = eye.getY() >> 4;
		if (ey >= 0 && ey < 16) {
			int i = index(eye.getX() >> 4, ey, eye.getZ() >> 4);
			if (open == 0 && !spectator) {
				List<Object> only = new ArrayList<Object>(1);
				only.add(entry(i));
				return only;
			}
			seen[i] = search;
			start(i);
		} else {
			// above or below the world: begin with the whole top or bottom layer
			int y = eye.getY() > 0 ? 15 : 0;
			for (int x = -distance; x <= distance; x++) for (int z = -distance; z <= distance; z++) {
				int i = index(x, y, z);
				if (!view.isBoxInFrustum(chunks[i].field_11071) || seen[i] == search) continue;
				seen[i] = search;
				start(i);
			}
		}
		for (int at = 0; at < end; at++) {
			int side = from[at], ways = went[at];
			ChunkAssemblyHelper inside = walls && side >= 0 ? chunks[queue[at]].method_10170() : null;
			for (int d = 0; d < 6; d++) {
				if (walls && (ways & 1 << (d ^ 1)) != 0) continue; // never back
				int x = cx[at] + DX[d], y = cy[at] + DY[d], z = cz[at] + DZ[d];
				if (y < 0 || y >= 16 || Math.abs(x - hx) > distance || Math.abs(z - hz) > distance) continue;
				int i = index(x, y, z);
				if (seen[i] == search || inside != null && !inside.isVisibleThrough(SIDES[side ^ 1], SIDES[d])) continue;
				seen[i] = search;
				if (view.isBoxInFrustum(chunks[i].field_11071)) visit(i, x, y, z, d, ways | 1 << d);
			}
		}
		List<Object> all = new ArrayList<Object>(end);
		for (int at = 0; at < end; at++) all.add(entry(queue[at]));
		return all;
	}

	private void start(int i) {
		BlockPos p = chunks[i].getPos();
		visit(i, p.getX() >> 4, p.getY() >> 4, p.getZ() >> 4, -1, 0);
	}
}
