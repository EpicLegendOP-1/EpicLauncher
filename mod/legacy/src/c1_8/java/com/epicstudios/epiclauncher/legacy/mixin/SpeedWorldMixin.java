package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.legacy.Clouds;
import com.epicstudios.epiclauncher.legacy.Speed;
import com.mojang.blaze3d.platform.GlStateManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.texture.TextureManager;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Clouds that stay on the graphics card, and the switch for the big chunk buffers. */
@Mixin(WorldRenderer.class)
public abstract class SpeedWorldMixin {
	@Shadow @Final private static Identifier CLOUDS;
	@Shadow @Final private TextureManager textureManager;
	@Shadow private ClientWorld world;
	@Shadow private int ticks;

	@Shadow public abstract void reload();

	@Inject(method = "renderFancyClouds", at = @At("HEAD"), cancellable = true)
	private void epic$clouds(float delta, int pass, CallbackInfo ci) {
		if (pass != 2 || !Speed.on()) return; // the others are for red and blue 3D glasses
		Entity e = MinecraftClient.getInstance().getCameraEntity();
		double x = e.prevX + (e.x - e.prevX) * delta + (ticks + delta) * 0.029999999329447746;
		double z = e.prevZ + (e.z - e.prevZ) * delta;
		float y = (float) (e.prevTickY + (e.y - e.prevTickY) * delta);
		GlStateManager.disableCull();
		textureManager.bindTexture(CLOUDS);
		GlStateManager.enableBlend();
		GlStateManager.blendFuncSeparate(770, 771, 1, 0);
		Vec3d c = world.getCloudColor(delta);
		Clouds.draw(x / 12, world.dimension.getCloudHeight() - y + 0.33f, z / 12 + 0.33000001311302185, (float) c.x, (float) c.y, (float) c.z);
		GlStateManager.clearColor(); // forgets the colour: the clouds changed it
		GlStateManager.color(1, 1, 1, 1);
		GlStateManager.disableBlend();
		GlStateManager.enableCull();
		ci.cancel();
	}

	@Inject(method = "reload()V", at = @At("HEAD"))
	private void epic$choose(CallbackInfo ci) { Speed.regions = Speed.wantsRegions(); }

	@Inject(method = "setupTerrain", at = @At("HEAD"))
	private void epic$switched(CallbackInfo ci) {
		if (Speed.regions != Speed.wantsRegions()) reload();
	}
}
