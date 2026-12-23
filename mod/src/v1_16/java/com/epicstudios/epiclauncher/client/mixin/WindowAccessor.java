package com.epicstudios.epiclauncher.client.mixin;

import com.mojang.blaze3d.platform.Window;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Window.class)
public interface WindowAccessor {
	@Accessor("framebufferWidth") void epic$width(int width);

	@Accessor("framebufferHeight") void epic$height(int height);
}
