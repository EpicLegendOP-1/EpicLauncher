package com.epicstudios.epiclauncher.client.mixin;

import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.client.rewind.Replay;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Freelook gives the camera its own angles, and Epic Rewind puts it anywhere. */
@Mixin(Camera.class)
public abstract class CameraMixin {
	@Shadow protected abstract void setPosition(Vec3 pos);

	@Shadow protected abstract void setRotation(float yaw, float pitch);

	@Inject(method = {"alignWithEntity", "setup"}, at = @At("HEAD"))
	private void epic$replayView(CallbackInfo ci, @Local(argsOnly = true) float partial) {
		Replay r = Replay.active();
		if (r != null) r.beforeDraw(partial);
	}

	@Inject(method = {"alignWithEntity", "setup"}, at = @At("TAIL"))
	private void epic$replay(CallbackInfo ci, @Local(argsOnly = true) float partial) {
		Replay r = Replay.active();
		double[] c = r == null ? null : r.camera(partial);
		if (c == null) return;
		setRotation((float) c[3], (float) c[4]);
		setPosition(new Vec3(c[0], c[1], c[2]));
	}

	@WrapOperation(method = {"alignWithEntity", "setup"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getViewYRot(F)F"))
	private float epic$yaw(Entity e, float partial, Operation<Float> call) {
		return Modules.FREELOOK.active() ? Modules.FREELOOK.yaw() : call.call(e, partial);
	}

	@WrapOperation(method = {"alignWithEntity", "setup"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getViewXRot(F)F"))
	private float epic$pitch(Entity e, float partial, Operation<Float> call) {
		return Modules.FREELOOK.active() ? Modules.FREELOOK.pitch() : call.call(e, partial);
	}
}
