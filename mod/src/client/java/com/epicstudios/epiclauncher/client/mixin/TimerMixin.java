package com.epicstudios.epiclauncher.client.mixin;

import com.epicstudios.epiclauncher.client.rewind.Replay;
import com.epicstudios.epiclauncher.client.rewind.ReplayTimer;
import net.minecraft.client.DeltaTracker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A replay has its own clock: pause, slow motion and frame-by-frame export. */
@Mixin(DeltaTracker.Timer.class)
public class TimerMixin implements ReplayTimer {
	@Shadow private float deltaTicks;
	@Shadow private float deltaTickResidual;
	@Shadow private long lastMs;

	@Inject(method = "advanceGameTime(J)I", at = @At("HEAD"), cancellable = true)
	private void epic$clock(long ms, CallbackInfoReturnable<Integer> cir) {
		Replay r = Replay.active();
		if (r == null) return;
		lastMs = ms;
		cir.setReturnValue(r.frame(this));
	}

	@Override
	public int epic$advance(float ticks) {
		deltaTicks = ticks;
		deltaTickResidual += ticks;
		int whole = (int) deltaTickResidual;
		deltaTickResidual -= whole;
		return whole;
	}

	@Override
	public void epic$partial(float partial) {
		deltaTickResidual = partial;
	}
}
