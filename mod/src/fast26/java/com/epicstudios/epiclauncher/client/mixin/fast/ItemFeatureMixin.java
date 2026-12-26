package com.epicstudios.epiclauncher.client.mixin.fast;

import com.epicstudios.epiclauncher.platform.FarDetail;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.List;
import net.minecraft.client.renderer.feature.ItemFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** See FarDetail. */
@Mixin(ItemFeatureRenderer.class)
public class ItemFeatureMixin {
	@Unique private RenderType epic$type;
	@Unique private VertexConsumer epic$target;

	@Inject(method = "prepareMainSubmit", at = @At("HEAD"))
	private void epic$start(CallbackInfo ci) {
		epic$type = null;
	}

	@WrapOperation(method = "prepareMainSubmit", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/feature/ItemFeatureRenderer$Submit;quads()Ljava/util/List;"))
	private List<BakedQuad> epic$faces(ItemFeatureRenderer.Submit submit, Operation<List<BakedQuad>> original) {
		return FarDetail.faces(submit, original.call(submit));
	}

	/** The faces of one item nearly always go to the same place. Looking that up for every face costs a lot with Iris. */
	@WrapOperation(method = "prepareMainSubmit", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/feature/ItemFeatureRenderer;getVertexBuilder(Lnet/minecraft/client/renderer/rendertype/RenderType;)Lcom/mojang/blaze3d/vertex/VertexConsumer;"))
	private VertexConsumer epic$same(ItemFeatureRenderer self, RenderType type, Operation<VertexConsumer> original) {
		if (type != epic$type || !type.canConsolidateConsecutiveGeometry()) {
			epic$target = original.call(self, type);
			epic$type = type;
		}
		return epic$target;
	}
}
