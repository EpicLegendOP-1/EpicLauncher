package com.epicstudios.epiclauncher.client.mixin;

import java.util.Map;
import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(KeyMapping.class)
public interface KeyAccessor {
	/** The groups of Minecraft's controls screen; a key of an unknown group would crash it. */
	@Accessor("CATEGORY_SORT_ORDER") static Map<String, Integer> epic$groups() { throw new AssertionError(); }
}
