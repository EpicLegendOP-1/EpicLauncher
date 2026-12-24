package com.epicstudios.epiclauncher.legacy;

import com.mojang.blaze3d.platform.GlStateManager;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.util.math.Direction;
import org.lwjgl.opengl.GL11;

/** Keeps the shapes of items on the graphics card. Minecraft puts together the hundreds of faces of a sword in every frame. */
public final class Items {
	private static final int MOST = 1024;

	private static final class Shape {
		/** Leather armor, potions and the like: their colour depends on the item. */
		private boolean coloured;
		private int plain, glint, glintColour;
	}

	private static final Map<BakedModel, Shape> SHAPES = new IdentityHashMap<BakedModel, Shape>();
	private static boolean making;

	private Items() {}

	/** Draws the model from the graphics card and returns true; `draw` is how Minecraft does it. colour: -1, or that of the glint. */
	public static boolean draw(BakedModel model, int colour, Runnable draw) {
		if (making || Speed.recording || !Speed.on()) return false;
		Shape s = SHAPES.get(model);
		if (s == null) {
			if (SHAPES.size() >= MOST) clear();
			SHAPES.put(model, s = new Shape());
			for (BakedQuad q : model.getQuads()) s.coloured |= q.hasColor();
			for (Direction d : Direction.values()) for (BakedQuad q : model.getByDirection(d)) s.coloured |= q.hasColor();
		}
		int list;
		if (colour == -1) {
			if (s.coloured) return false;
			if (s.plain == 0) s.plain = make(draw);
			list = s.plain;
		} else {
			if (s.glintColour != colour) { // an RGB glint changes all the time, so wait until a colour stays
				s.glintColour = colour;
				if (s.glint != 0) GL11.glDeleteLists(s.glint, 1);
				s.glint = 0;
				return false;
			}
			if (s.glint == 0) s.glint = make(draw);
			list = s.glint;
		}
		GL11.glCallList(list);
		GlStateManager.clearColor(); // the faces have their own
		return true;
	}

	private static int make(Runnable draw) {
		int list = GL11.glGenLists(1);
		making = true;
		GL11.glNewList(list, GL11.GL_COMPILE);
		try {
			draw.run();
		} finally {
			GL11.glEndList();
			making = false;
		}
		return list;
	}

	/** After a change of resource packs. */
	public static void clear() {
		for (Shape s : SHAPES.values()) {
			if (s.plain != 0) GL11.glDeleteLists(s.plain, 1);
			if (s.glint != 0) GL11.glDeleteLists(s.glint, 1);
		}
		SHAPES.clear();
	}
}
