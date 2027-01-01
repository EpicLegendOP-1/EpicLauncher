package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.legacy.Shapes;
import com.epicstudios.epiclauncher.legacy.Shine;
import net.minecraft.client.render.entity.feature.ArmorFeatureRenderer;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ArmorItem;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Worn armor: see Shine. */
@Mixin(ArmorFeatureRenderer.class)
public class WornMixin {
	@Inject(method = "getArmorTexture(Lnet/minecraft/item/ArmorItem;ZLjava/lang/String;)Lnet/minecraft/util/Identifier;", at = @At("HEAD"), cancellable = true)
	private void epic$texture(ArmorItem item, boolean second, String extra, CallbackInfoReturnable<Identifier> cir) {
		Identifier t = Shine.texture(item.getMaterial().ordinal(), item.getMaterial().getName(), second, extra);
		if (t != null) cir.setReturnValue(t);
	}

	@Inject(method = "renderGlint", at = @At("HEAD"), cancellable = true)
	private void epic$far(LivingEntity e, EntityModel model, float a, float b, float c, float d, float f, float g, float h, CallbackInfo ci) {
		if (Shine.far(e)) ci.cancel();
	}

	private static final String DRAW = "Lnet/minecraft/client/render/entity/model/EntityModel;render(Lnet/minecraft/entity/Entity;FFFFFF)V";

	@Inject(method = "renderFeature", at = @At(value = "INVOKE", target = DRAW))
	private void epic$mark(CallbackInfo ci) { Shapes.mark(); }

	@Redirect(method = "renderGlint", at = @At(value = "INVOKE", target = DRAW))
	private void epic$again(EntityModel model, Entity e, float a, float b, float c, float d, float f, float g) {
		if (!Shapes.again()) model.render(e, a, b, c, d, f, g);
	}
}
