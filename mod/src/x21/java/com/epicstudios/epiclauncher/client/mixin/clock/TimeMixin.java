package com.epicstudios.epiclauncher.client.mixin.clock;

import com.epicstudios.epiclauncher.client.Modules;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ClientLevel.ClientLevelData.class)
public class TimeMixin {
	@ModifyReturnValue(method = "getDayTime", at = @At("RETURN"))
	private long epic$time(long ticks) {
		return Modules.TIME.time(ticks);
	}
}
