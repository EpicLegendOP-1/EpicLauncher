package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.legacy.Clouds;
import com.epicstudios.epiclauncher.legacy.Regions;
import com.epicstudios.epiclauncher.legacy.Sections;
import com.epicstudios.epiclauncher.legacy.Speed;
import com.mojang.blaze3d.platform.GlStateManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.CameraView;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.texture.TextureManager;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Clouds that stay on the graphics card, and chunks that are drawn many at a time. */
@Mixin(WorldRenderer.class)
public abstract class SpeedWorldMixin {
	@Shadow @Final private static Identifier CLOUDS;
	@Shadow @Final private TextureManager textureManager;
	@Shadow private MinecraftClient client;
	@Shadow private ClientWorld world;
	@Shadow private int ticks;
	/** All sections, near ones first. */
	@Shadow private BufferBuilder[] field_1912;
	@Shadow private int field_1893, field_1896;

	/** Those of them that aren't known to be empty. */
	@Unique private BufferBuilder[] epic$filled = new BufferBuilder[0];
	@Unique private int epic$count, epic$frame;

	@Shadow public abstract void reload();

	@Inject(method = "method_1382", at = @At("HEAD"), cancellable = true)
	private void epic$clouds(float delta, CallbackInfo ci) {
		if (client.options.anaglyph3d || !Speed.on()) return;
		Entity e = client.field_6279;
		double x = e.prevX + (e.x - e.prevX) * delta + (ticks + delta) * 0.029999999329447746;
		double z = e.prevZ + (e.z - e.prevZ) * delta;
		float y = (float) (e.prevTickY + (e.y - e.prevTickY) * delta);
		GlStateManager.disableCull();
		textureManager.bindTexture(CLOUDS);
		GlStateManager.enableBlend();
		GlStateManager.blendFuncSeparate(770, 771, 1, 0);
		Vec3d c = world.getCloudColor(delta);
		Clouds.draw(x / 12, world.dimension.getCloudHeight() - y + 0.33f, z / 12 + 0.33000001311302185, (float) c.x, (float) c.y, (float) c.z);
		GlStateManager.color(1, 1, 1, 1);
		GlStateManager.disableBlend();
		GlStateManager.enableCull();
		ci.cancel();
	}

	@Inject(method = "reload()V", at = @At("HEAD"))
	private void epic$choose(CallbackInfo ci) { Speed.regions = Speed.wantsRegions() && !client.options.advancedOpengl; }

	@Inject(method = "reload()V", at = @At("RETURN"))
	private void epic$reloaded(CallbackInfo ci) { Sections.changed = true; }

	/** The sections are about to move and to be sorted again. */
	@Inject(method = "method_1383", at = @At("HEAD"))
	private void epic$moved(int x, int y, int z, CallbackInfo ci) { Sections.changed = true; }

	@Unique
	private void epic$list() {
		if (!Sections.changed) return;
		Sections.changed = false;
		if (epic$filled.length != field_1912.length) epic$filled = new BufferBuilder[field_1912.length];
		int n = 0;
		for (BufferBuilder b : field_1912) if (!b.method_1315()) epic$filled[n++] = b;
		epic$count = n;
	}

	/** Which sections can be seen; those that could a moment ago are checked every 16th frame. */
	@Inject(method = "method_1373", at = @At("HEAD"), cancellable = true)
	private void epic$visible(CameraView view, float delta, CallbackInfo ci) {
		if (Speed.regions != (Speed.wantsRegions() && !client.options.advancedOpengl)) reload();
		if (!Speed.regions || field_1912 == null) return;
		epic$list();
		epic$frame++;
		for (int i = 0; i < epic$count; i++) {
			BufferBuilder b = epic$filled[i];
			if (!b.field_1790 || (i + epic$frame & 15) == 0) b.method_1310(view);
		}
		ci.cancel();
	}

	@Inject(method = "method_1368", at = @At("HEAD"), cancellable = true)
	private void epic$together(int start, int end, int layer, double delta, CallbackInfoReturnable<Integer> cir) {
		if (!Speed.regions) return;
		epic$list();
		LivingEntity e = client.field_6279;
		Regions.view(e.prevTickX + (e.x - e.prevTickX) * delta, e.prevTickY + (e.y - e.prevTickY) * delta, e.prevTickZ + (e.z - e.prevTickZ) * delta);
		client.gameRenderer.beforeWorldRender(delta); // the light
		Sections.begin();
		boolean far = layer == 1; // water: far sections first
		int drawn = 0;
		for (int i = 0; i < epic$count; i++) {
			BufferBuilder b = epic$filled[far ? epic$count - 1 - i : i];
			if (!b.field_1790 || b.field_1791[layer]) continue;
			Regions.add(((Sections.Holder) b).epic$part(layer), far);
			drawn++;
		}
		Regions.flush();
		Sections.end();
		client.gameRenderer.afterWorldRender(delta);
		if (!far) {
			field_1893 += field_1912.length;
			field_1896 += drawn;
		}
		cir.setReturnValue(drawn);
	}
}
