package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.client.Modules;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.world.World;
import net.minecraft.world.level.LevelProperties;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Weather Changer and Time Changer (only what the player sees, never the server's world). */
@Mixin(World.class)
public class WorldMixin {
	@Inject(method = "getRainGradient", at = @At("RETURN"), cancellable = true)
	private void epic$rain(float delta, CallbackInfoReturnable<Float> cir) {
		if ((Object) this instanceof ClientWorld && Modules.WEATHER.enabled()) cir.setReturnValue(Modules.WEATHER.rain(cir.getReturnValue()));
	}

	@Inject(method = "getThunderGradient", at = @At("RETURN"), cancellable = true)
	private void epic$thunder(float delta, CallbackInfoReturnable<Float> cir) {
		if ((Object) this instanceof ClientWorld && Modules.WEATHER.enabled()) cir.setReturnValue(Modules.WEATHER.thunder(cir.getReturnValue()));
	}

	@Redirect(method = {"getSkyAngle", "getMoonPhase"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/LevelProperties;getTimeOfDay()J"))
	private long epic$time(LevelProperties p) {
		return (Object) this instanceof ClientWorld ? Modules.TIME.time(p.getTimeOfDay()) : p.getTimeOfDay();
	}
}
