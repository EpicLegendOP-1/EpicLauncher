package com.epicstudios.epiclauncher.legacy;

import com.epicstudios.epiclauncher.client.Key;
import com.epicstudios.epiclauncher.legacy.mixin.KeyAccessor;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.KeyBinding;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

/** Key bindings of Minecraft 1.8.9. Mouse buttons have negative codes: the button minus 100. */
public final class LegacyKey extends Key {
	/** The client's own keys; they join Minecraft's list just before it reads options.txt. */
	private static final List<LegacyKey> OWN = new ArrayList<LegacyKey>();

	private final KeyBinding k;
	private final boolean own;
	// this Minecraft gives a key to one binding only, so the client counts for itself
	private boolean pressed;
	private int presses;

	LegacyKey(KeyBinding k, boolean own) {
		this.k = k;
		this.own = own;
		if (own) OWN.add(this);
	}

	public static KeyBinding[] withOwn(KeyBinding[] keys) {
		List<KeyBinding> all = new ArrayList<KeyBinding>(java.util.Arrays.asList(keys));
		for (LegacyKey o : OWN) if (!all.contains(o.k)) all.add(o.k);
		return all.toArray(new KeyBinding[0]);
	}

	public static void pressed(int code) {
		if (code != 0) for (LegacyKey o : OWN) if (o.k.getCode() == code) o.presses++;
	}

	public static void state(int code, boolean down) {
		if (code != 0) for (LegacyKey o : OWN) if (o.k.getCode() == code) o.pressed = down;
	}

	public static void releaseAll() {
		for (LegacyKey o : OWN) {
			o.pressed = false;
			o.presses = 0;
		}
	}

	/** The name a key is saved under, also used in Press. */
	static String name(int code) { return "legacy." + code; }

	@Override public String title() { return k.getTranslationKey(); }

	@Override public String label() { return unset() ? "Not set" : GameOptions.getFormattedNameForKeyCode(k.getCode()); }

	@Override public String bound() { return name(k.getCode()); }

	@Override public boolean unset() { return k.getCode() == 0; }

	@Override public void bind(Press p) {
		k.setCode(p == null || p.name == null ? 0 : Integer.parseInt(p.name.substring(7)));
		KeyBinding.updateKeysByCode();
		MinecraftClient.getInstance().options.save();
	}

	@Override public boolean down() { return own ? pressed : k.isPressed(); }

	@Override public boolean clicked() {
		if (!own) return k.wasPressed();
		if (presses == 0) return false;
		presses--;
		return true;
	}

	@Override public void press(boolean down) { ((KeyAccessor) k).epic$setPressed(down); }

	@Override public boolean held() {
		int c = k.getCode();
		return c < 0 ? Mouse.isButtonDown(c + 100) : c != 0 && Keyboard.isKeyDown(c);
	}
}
