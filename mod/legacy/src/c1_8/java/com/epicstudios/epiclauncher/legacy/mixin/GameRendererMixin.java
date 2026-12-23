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
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.ClientPlayerEntity;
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
	@Shadow @Final private MinecraftClient client;

	/** While a video is exported the window only shows the progress; leaving out the world makes it faster. */
	@Redirect(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/GameRenderer;renderWorld(FJ)V"))
	private void epic$world(GameRenderer g, float delta, long until) {
		if (Exporter.skipsWorld()) GlStateManager.clear(16640);
		else g.renderWorld(delta, until);
	}

	@Inject(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gl/Framebuffer;bind(Z)V", shift = At.Shift.AFTER))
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

	/** The free camera may look out of the ground, like a spectator. */
	@Redirect(method = "renderWorld(IFJ)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/player/ClientPlayerEntity;isSpectator()Z"))
	private boolean epic$ghost(ClientPlayerEntity p) { return p.isSpectator() || LegacyReplay.freeCamera() != null; }

	@Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
	private void epic$zoom(float delta, boolean world, CallbackInfoReturnable<Float> cir) {
		if (world) cir.setReturnValue(Playback.fov(Modules.ZOOM.fov(cir.getReturnValue())));
	}

	@Redirect(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/player/ClientPlayerEntity;increaseTransforms(FF)V"))
	private void epic$turn(ClientPlayerEntity player, float dx, float dy) {
		float k = (float) Modules.ZOOM.mouse();
		// up is positive here
		if (Modules.FREELOOK.active()) Modules.FREELOOK.turn(dx * k, -dy * k);
		else player.increaseTransforms(dx * k, dy * k);
	}

	@Inject(method = "transformCamera", at = @At("HEAD"))
	private void epic$look(float delta, CallbackInfo ci) {
		// chunks are only sorted out again when the player turns, not when the camera does
		if (Modules.FREELOOK.active()) client.worldRenderer.scheduleTerrainUpdate();
	}

	@Redirect(method = "transformCamera", at = @At(value = "FIELD", opcode = Opcodes.GETFIELD, target = "Lnet/minecraft/entity/Entity;yaw:F"))
	private float epic$yaw(Entity e) { return Modules.FREELOOK.active() ? Modules.FREELOOK.yaw() : e.yaw; }

	@Redirect(method = "transformCamera", at = @At(value = "FIELD", opcode = Opcodes.GETFIELD, target = "Lnet/minecraft/entity/Entity;prevYaw:F"))
	private float epic$yaw0(Entity e) { return Modules.FREELOOK.active() ? Modules.FREELOOK.yaw() : e.prevYaw; }

	@Redirect(method = "transformCamera", at = @At(value = "FIELD", opcode = Opcodes.GETFIELD, target = "Lnet/minecraft/entity/Entity;pitch:F"))
	private float epic$pitch(Entity e) { return Modules.FREELOOK.active() ? Modules.FREELOOK.pitch() : e.pitch; }

	@Redirect(method = "transformCamera", at = @At(value = "FIELD", opcode = Opcodes.GETFIELD, target = "Lnet/minecraft/entity/Entity;prevPitch:F"))
	private float epic$pitch0(Entity e) { return Modules.FREELOOK.active() ? Modules.FREELOOK.pitch() : e.prevPitch; }

	/** Raises only the brightness the light map is drawn with, not the saved option. */
	@Redirect(method = "updateLightmap", at = @At(value = "FIELD", opcode = Opcodes.GETFIELD, target = "Lnet/minecraft/client/option/GameOptions;gamma:F"))
	private float epic$gamma(GameOptions o) { return Modules.FULLBRIGHT.gamma(o.gamma); }

	@Inject(method = "bobViewWhenHurt", at = @At("HEAD"), cancellable = true)
	private void epic$hurtCam(CallbackInfo ci) {
		if (Modules.HURT_CAM.enabled()) ci.cancel();
	}

	@Redirect(method = "setupCamera", at = @At(value = "FIELD", opcode = Opcodes.GETFIELD, target = "Lnet/minecraft/entity/player/ClientPlayerEntity;timeInPortal:F"))
	private float epic$nausea(ClientPlayerEntity p) { return p.timeInPortal * LegacyGame.distortion / 100; }

	@Redirect(method = "setupCamera", at = @At(value = "FIELD", opcode = Opcodes.GETFIELD, target = "Lnet/minecraft/entity/player/ClientPlayerEntity;lastTimeInPortal:F"))
	private float epic$nausea0(ClientPlayerEntity p) { return p.lastTimeInPortal * LegacyGame.distortion / 100; }
}
