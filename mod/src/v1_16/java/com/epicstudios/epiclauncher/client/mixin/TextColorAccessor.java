package com.epicstudios.epiclauncher.client.mixin;

import net.minecraft.network.chat.TextColor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Epic Logo: ranks with a glint in the chat. Only for colors that were made for them, never for Minecraft's own. */
@Mixin(TextColor.class)
public interface TextColorAccessor {
	@Mutable @Accessor("value")
	void epic$set(int rgb);
}
