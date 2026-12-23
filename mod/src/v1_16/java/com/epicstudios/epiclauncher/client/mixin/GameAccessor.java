package com.epicstudios.epiclauncher.client.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Timer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Minecraft.class)
public interface GameAccessor {
	@Accessor("timer") Timer epic$timer();

	@Accessor("fps") static int epic$fps() { throw new AssertionError(); }
}
