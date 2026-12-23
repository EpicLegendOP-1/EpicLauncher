package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.client.rewind.Exporter;
import com.epicstudios.epiclauncher.client.rewind.Playback;
import com.epicstudios.epiclauncher.legacy.Blur;
import com.epicstudios.epiclauncher.legacy.LegacyGame;
import com.epicstudios.epiclauncher.legacy.LegacyReplay;
import com.mojang.blaze3d.platform.GlStateManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.ControllablePlayerEntity;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The camera of Epic Rewind, Zoom, Freelook, Fullbright, No Hurt Cam and No Nausea. */
@Mixin(GameRenderer.class)
public class GameRendererMixin {
	/** While a video is exported the window only shows the progress; leaving out the world makes it faster. */
	@Redirect(method = "renderGui", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/GameRenderer;renderWorld(FJ)V"))
	private void epic$world(GameRenderer g, float delta, long until) {
		if (Exporter.skipsWorld()) GlStateManager.clear(16640);
		else g.renderWorld(delta, until);
	}

	@Inject(method = "renderGui", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gl/Framebuffer;bind(Z)V", shift = At.Shift.AFTER))
	private void epic$blur(CallbackInfo ci) {
		Modules.MOTION_BLUR.safely(Blur::draw);
	}

	@Inject(method = "renderWorld(FJ)V", at = @At("HEAD"))
	private void epic$camera(float delta, long until, CallbackInfo ci) {
		LegacyReplay r = LegacyReplay.active();
		if (r != null) r.beginWorld(delta);
	}

	@Inject(method = "renderWorld(FJ)V", at = @At("RETURN"))
	private void epic$cameraBack(float delta, long until, CallbackInfo ci) {
		LegacyReplay r = LegacyReplay.active();
		if (r != null) r.endWorld();
	}

	@Inject(method = "renderHand(FI)V", at = @At("HEAD"), cancellable = true)
	private void epic$noHand(float delta, int eye, CallbackInfo ci) {
		if (LegacyReplay.freeCamera() != null) ci.cancel();
	}

	@Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
	private void epic$zoom(float delta, boolean world, CallbackInfoReturnable<Float> cir) {
		if (world) cir.setReturnValue(Playback.fov(Modules.ZOOM.fov(cir.getReturnValue())));
	}

	@Redirect(method = "renderGui", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/player/ControllablePlayerEntity;increaseTransforms(FF)V"))
	private void epic$turn(ControllablePlayerEntity player, float dx, float dy) {
		float k = (float) Modules.ZOOM.mouse();
		// up is positive here
		if (Modules.FREELOOK.active()) Modules.FREELOOK.turn(dx * k, -dy * k);
		else player.increaseTransforms(dx * k, dy * k);
	}

	@Redirect(method = "transformCamera", at = @At(value = "FIELD", opcode = Opcodes.GETFIELD, target = "Lnet/minecraft/entity/LivingEntity;yaw:F"))
	private float epic$yaw(LivingEntity e) { return Modules.FREELOOK.active() ? Modules.FREELOOK.yaw() : e.yaw; }

	@Redirect(method = "transformCamera", at = @At(value = "FIELD", opcode = Opcodes.GETFIELD, target = "Lnet/minecraft/entity/LivingEntity;prevYaw:F"))
	private float epic$yaw0(LivingEntity e) { return Modules.FREELOOK.active() ? Modules.FREELOOK.yaw() : e.prevYaw; }

	@Redirect(method = "transformCamera", at = @At(value = "FIELD", opcode = Opcodes.GETFIELD, target = "Lnet/minecraft/entity/LivingEntity;pitch:F"))
	private float epic$pitch(LivingEntity e) { return Modules.FREELOOK.active() ? Modules.FREELOOK.pitch() : e.pitch; }

	@Redirect(method = "transformCamera", at = @At(value = "FIELD", opcode = Opcodes.GETFIELD, target = "Lnet/minecraft/entity/LivingEntity;prevPitch:F"))
	private float epic$pitch0(LivingEntity e) { return Modules.FREELOOK.active() ? Modules.FREELOOK.pitch() : e.prevPitch; }

	/** Raises only the brightness the light map is drawn with, not the saved option. */
	@Redirect(method = "updateLightmap", at = @At(value = "FIELD", opcode = Opcodes.GETFIELD, target = "Lnet/minecraft/client/option/GameOptions;gamma:F"))
	private float epic$gamma(GameOptions o) { return Modules.FULLBRIGHT.gamma(o.gamma); }

	@Inject(method = "bobViewWhenHurt", at = @At("HEAD"), cancellable = true)
	private void epic$hurtCam(CallbackInfo ci) {
		if (Modules.HURT_CAM.enabled()) ci.cancel();
	}

	@Redirect(method = "setupCamera", at = @At(value = "FIELD", opcode = Opcodes.GETFIELD, target = "Lnet/minecraft/entity/player/ControllablePlayerEntity;timeInPortal:F"))
	private float epic$nausea(ControllablePlayerEntity p) { return p.timeInPortal * LegacyGame.distortion / 100; }

	@Redirect(method = "setupCamera", at = @At(value = "FIELD", opcode = Opcodes.GETFIELD, target = "Lnet/minecraft/entity/player/ControllablePlayerEntity;lastTimeInPortal:F"))
	private float epic$nausea0(ControllablePlayerEntity p) { return p.lastTimeInPortal * LegacyGame.distortion / 100; }
}
