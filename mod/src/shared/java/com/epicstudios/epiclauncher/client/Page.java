package com.epicstudios.epiclauncher.client;

import com.epicstudios.epiclauncher.Gfx;

/** A full-screen menu drawn by the client. Every Minecraft version hosts it in its own kind of screen. */
public abstract class Page {
	public final String title;
	/** Size in GUI pixels, and the window's size in real pixels. */
	public int width, height, windowW, windowH;
	/** Mouse position in GUI pixels, updated every frame. */
	public float mouseX, mouseY;

	protected Page(String title) {
		this.title = title;
	}

	/** True for pages that show the world itself, without Minecraft's blur and shade over it. */
	public boolean clear() { return false; }

	/** Called when the page opens and whenever the window changes size. */
	public void init() {}

	public void paintBackground(Gfx g) {}

	public void paintForeground(Gfx g) {}

	// Buttons: 0 left, 1 right, 2 middle. The methods return true when they used the input.
	public boolean onClick(double x, double y, int button) { return false; }

	public boolean onRelease(double x, double y, int button) { return false; }

	public boolean onScroll(double x, double y, double amount) { return false; }

	public boolean onKey(Key.Press p) { return false; }

	public boolean onType(String text) { return false; }

	/** Files were dropped on the window. Minecraft before 1.13 never hears of it. */
	public void onDrop(java.util.List<java.nio.file.Path> files) {}

	/** Escape was pressed, or the page closes itself. */
	public abstract void onClose();
}
