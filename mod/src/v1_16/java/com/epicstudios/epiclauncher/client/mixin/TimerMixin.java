package com.epicstudios.epiclauncher.client.mixin;

import com.epicstudios.epiclauncher.client.rewind.Replay;
import com.epicstudios.epiclauncher.client.rewind.ReplayTimer;
import net.minecraft.client.Timer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A replay has its own clock: pause, slow motion and frame-by-frame export. */
@Mixin(Timer.class)
public class TimerMixin implements ReplayTimer {
	@Shadow public float partialTick;
	@Shadow public float tickDelta;
	@Shadow private long lastMs;

	@Inject(method = "advanceTime", at = @At("HEAD"), cancellable = true)
	private void epic$clock(long ms, CallbackInfoReturnable<Integer> cir) {
		Replay r = Replay.active();
		if (r == null) return;
		lastMs = ms;
		cir.setReturnValue(r.frame(this));
	}

	@Override
	public int epic$advance(float ticks) {
		tickDelta = ticks;
		partialTick += ticks;
		int whole = (int) partialTick;
		partialTick -= whole;
		return whole;
	}

	@Override
	public void epic$partial(float partial) {
		partialTick = partial;
	}
}
