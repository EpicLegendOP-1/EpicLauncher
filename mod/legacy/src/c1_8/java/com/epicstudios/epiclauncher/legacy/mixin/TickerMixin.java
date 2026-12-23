package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.client.rewind.ReplayTimer;
import com.epicstudios.epiclauncher.legacy.LegacyReplay;
import net.minecraft.client.render.ClientTickTracker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A replay has its own clock: pause, slow motion and frame-by-frame export. */
@Mixin(ClientTickTracker.class)
public class TickerMixin implements ReplayTimer {
	@Shadow public int ticksThisFrame;
	@Shadow public float tickDelta;
	@Shadow public float lastFrameDuration;

	@Inject(method = "tick", at = @At("HEAD"), cancellable = true)
	private void epic$clock(CallbackInfo ci) {
		LegacyReplay r = LegacyReplay.active();
		if (r == null) return;
		ticksThisFrame = r.frame(this);
		ci.cancel();
	}

	@Override
	public int epic$advance(float ticks) {
		float t = lastFrameDuration + ticks;
		epic$partial(t - (int) t);
		return (int) t;
	}

	/** lastFrameDuration is, despite its name, the part of a tick that is left over. */
	@Override
	public void epic$partial(float partial) { lastFrameDuration = tickDelta = partial; }
}
