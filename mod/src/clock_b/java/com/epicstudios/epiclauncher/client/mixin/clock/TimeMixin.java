package com.epicstudios.epiclauncher.client.mixin.clock;

import com.epicstudios.epiclauncher.client.Modules;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.ClientClockManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Time Changer: the sun, moon and sky colours all follow this clock. */
@Mixin(ClientClockManager.ClientClockInstance.class)
public class TimeMixin {
	@ModifyReturnValue(method = "totalTicks", at = @At("RETURN"))
	private long epic$time(long ticks) {
		return Modules.TIME.time(ticks);
	}
}
