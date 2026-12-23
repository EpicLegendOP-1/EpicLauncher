package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.legacy.LegacyReplay;
import net.minecraft.entity.player.ControllablePlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The replayed player moves like it was recorded. */
@Mixin(ControllablePlayerEntity.class)
public class PlayerMixin {
	@Inject(method = "tick()V", at = @At("HEAD"))
	private void epic$before(CallbackInfo ci) {
		LegacyReplay r = LegacyReplay.active();
		if (r != null) r.beforePlayerTick((ControllablePlayerEntity) (Object) this);
	}

	@Inject(method = "tick()V", at = @At("RETURN"))
	private void epic$after(CallbackInfo ci) {
		LegacyReplay r = LegacyReplay.active();
		if (r != null) r.afterPlayerTick((ControllablePlayerEntity) (Object) this);
	}
}
