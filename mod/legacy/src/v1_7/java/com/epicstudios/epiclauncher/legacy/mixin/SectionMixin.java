package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.legacy.Regions;
import com.epicstudios.epiclauncher.legacy.Sections;
import com.epicstudios.epiclauncher.legacy.Speed;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.Tessellator;
import net.minecraft.entity.LivingEntity;
import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A chunk section (the name is a mistake in the mappings): its faces go to the big buffers. */
@Mixin(BufferBuilder.class)
public class SectionMixin implements Sections.Holder {
	@Shadow private static Tessellator tessellator;
	@Shadow public int field_1781, field_1782, field_1783;
	@Shadow public boolean[] field_1791;

	@Unique private Sections.Part[] epic$parts;

	@Override
	public Sections.Part epic$part(int layer) {
		if (epic$parts == null) epic$parts = new Sections.Part[] {new Sections.Part(), new Sections.Part()};
		return epic$parts[layer];
	}

	@Inject(method = "method_6875", at = @At("HEAD"), cancellable = true)
	private void epic$begin(int layer, CallbackInfo ci) {
		if (!Speed.regions) return;
		tessellator.begin();
		tessellator.offset(-field_1781, -field_1782, -field_1783);
		ci.cancel();
	}

	@Redirect(method = "method_6873", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/Tessellator;end()I"))
	private int epic$together(Tessellator t, int layer, LivingEntity e) {
		if (!Speed.regions) return t.end();
		Sections.upload(t, epic$part(layer), layer, field_1781, field_1782, field_1783);
		return 0;
	}

	@Redirect(method = "method_6873", at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL11;glPopMatrix()V", remap = false))
	private void epic$noMatrix() {
		if (!Speed.regions) GL11.glPopMatrix();
	}

	@Redirect(method = "method_6873", at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL11;glEndList()V", remap = false))
	private void epic$noList() {
		if (!Speed.regions) GL11.glEndList();
	}

	@Inject(method = "method_6874", at = @At("RETURN"))
	private void epic$built(LivingEntity e, CallbackInfo ci) {
		Sections.changed = true;
		for (int i = 0; i < 2; i++) if (field_1791[i]) Regions.free(epic$part(i));
	}

	@Inject(method = "method_1312", at = @At("HEAD"))
	private void epic$clear(CallbackInfo ci) {
		Sections.changed = true;
		for (int i = 0; i < 2; i++) Regions.free(epic$part(i));
	}
}
