package com.epicstudios.epiclauncher.client.rewind;

import com.epicstudios.epiclauncher.Gfx;
import com.epicstudios.epiclauncher.client.Game;
import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

/** Draws like the Gfx it is given and also writes the drawing down, so a replay can show the same menu again. */
final class Tape implements Gfx {
	private static final int FILL = 0, GRADIENT = 1, TEXT = 2, IMAGE = 3, ICON = 4, PUSH = 5, POP = 6, ITEM = 7, ITEM_BAR = 8, CLIP = 9, END_CLIP = 10, LAYER = 11;

	private final Gfx g;
	private final DataOutputStream o;

	Tape(Gfx g, DataOutputStream o) {
		this.g = g;
		this.o = o;
	}

	private void op(int type, int... v) {
		try {
			o.writeByte(type);
			for (int i : v) o.writeShort(i);
		} catch (IOException e) {
			throw new IllegalStateException(e); // writing to memory can't fail
		}
	}

	private void number(int v) {
		try {
			o.writeInt(v);
		} catch (IOException e) {
			throw new IllegalStateException(e);
		}
	}

	private void word(String s) {
		try {
			o.writeUTF(s.length() > 2000 ? s.substring(0, 2000) : s);
		} catch (IOException e) {
			throw new IllegalStateException(e);
		}
	}

	@Override public void fill(int x0, int y0, int x1, int y1, int argb) {
		g.fill(x0, y0, x1, y1, argb);
		op(FILL, x0, y0, x1, y1);
		number(argb);
	}

	@Override public void gradient(int x0, int y0, int x1, int y1, int top, int bottom) {
		g.gradient(x0, y0, x1, y1, top, bottom);
		op(GRADIENT, x0, y0, x1, y1);
		number(top);
		number(bottom);
	}

	@Override public void text(String s, int x, int y, int argb, boolean shadow) {
		g.text(s, x, y, argb, shadow);
		op(TEXT, x, y, shadow ? 1 : 0);
		number(argb);
		word(s);
	}

	@Override public int textWidth(String s) { return g.textWidth(s); }

	@Override public void image(String path, int x, int y, int w, int h) {
		g.image(path, x, y, w, h);
		op(IMAGE, x, y, w, h);
		word(path);
	}

	@Override public void icon(String name, int x, int y, int size, int argb) {
		g.icon(name, x, y, size, argb);
		op(ICON, x, y, size);
		number(argb);
		word(name);
	}

	@Override public void cape(Object texture, int x, int y, int w, int h) { g.cape(texture, x, y, w, h); }

	@Override public void preview(int x, int y, int w, int h) { g.preview(x, y, w, h); }

	@Override public void push(float x, float y, float scale) {
		g.push(x, y, scale);
		op(PUSH);
		number(Float.floatToIntBits(x));
		number(Float.floatToIntBits(y));
		number(Float.floatToIntBits(scale));
	}

	@Override public void pop() {
		g.pop();
		op(POP);
	}

	private void stack(int type, Object item, int x, int y) {
		if (item == null || Game.I.empty(item)) return;
		op(type, x, y);
		word(Game.I.id(item));
	}

	@Override public void item(Object stack, int x, int y) {
		g.item(stack, x, y);
		stack(ITEM, stack, x, y);
	}

	@Override public void itemBar(Object stack, int x, int y) {
		g.itemBar(stack, x, y);
		stack(ITEM_BAR, stack, x, y);
	}

	@Override public void effect(Object effect, int x, int y) { g.effect(effect, x, y); }

	@Override public void clip(int x0, int y0, int x1, int y1) {
		g.clip(x0, y0, x1, y1);
		op(CLIP, x0, y0, x1, y1);
	}

	@Override public void endClip() {
		g.endClip();
		op(END_CLIP);
	}

	@Override public void layer() {
		g.layer();
		op(LAYER);
	}

	@Override public int width() { return g.width(); }

	@Override public int height() { return g.height(); }

	/** Draws what was written down. */
	static void play(byte[] tape, Gfx g) throws IOException {
		DataInputStream in = new DataInputStream(new ByteArrayInputStream(tape));
		int pushed = 0, clipped = 0;
		try {
			for (int type; (type = in.read()) >= 0;) {
				if (type == POP) {
					g.pop();
					pushed--;
				} else if (type == END_CLIP) {
					g.endClip();
					clipped--;
				} else if (type == LAYER) g.layer();
				else if (type == PUSH) {
					g.push(in.readFloat(), in.readFloat(), in.readFloat());
					pushed++;
				} else {
					int a = in.readShort(), b = in.readShort();
					if (type == ITEM || type == ITEM_BAR) {
						Object item = Game.I.item(in.readUTF());
						if (item == null) continue;
						if (type == ITEM) g.item(item, a, b);
						else g.itemBar(item, a, b);
						continue;
					}
					int c = in.readShort();
					if (type == TEXT) {
						int colour = in.readInt();
						g.text(in.readUTF(), a, b, colour, c != 0);
						continue;
					}
					if (type == ICON) {
						int colour = in.readInt();
						g.icon(in.readUTF(), a, b, c, colour);
						continue;
					}
					int d = in.readShort();
					if (type == FILL) g.fill(a, b, c, d, in.readInt());
					else if (type == GRADIENT) g.gradient(a, b, c, d, in.readInt(), in.readInt());
					else if (type == IMAGE) g.image(in.readUTF(), a, b, c, d);
					else if (type == CLIP) {
						g.clip(a, b, c, d);
						clipped++;
					} else throw new IOException("Unknown drawing " + type);
				}
			}
		} finally {
			while (clipped-- > 0) g.endClip();
			while (pushed-- > 0) g.pop();
		}
	}
}
