package com.epicstudios.epiclauncher.client.mixin.glint;

import com.epicstudios.epiclauncher.platform.FarDetail;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.List;
import net.minecraft.client.renderer.feature.ItemFeatureRenderer;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 26.2 draws enchanted items a second time for their shine. Far away that is left out, see FarDetail. */
@Mixin(ItemFeatureRenderer.class)
public class ItemGlintMixin {
	@Unique private RenderType epic$glintType;
	@Unique private VertexConsumer epic$glint;

	@Inject(method = "prepareFoilSubmit", at = @At("HEAD"), cancellable = true)
	private void epic$near(CallbackInfo ci, @Local(argsOnly = true) ItemFeatureRenderer.Submit submit) {
		epic$glintType = null;
		if (submit.foilType() != ItemStackRenderState.FoilType.NONE && FarDetail.far(submit.pose().pose())) ci.cancel();
	}

	@WrapOperation(method = "prepareFoilSubmit", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/feature/ItemFeatureRenderer$Submit;quads()Ljava/util/List;"))
	private List<BakedQuad> epic$faces(ItemFeatureRenderer.Submit submit, Operation<List<BakedQuad>> original) {
		return FarDetail.faces(submit, original.call(submit));
	}

	@WrapOperation(method = "prepareFoilSubmit", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/feature/ItemFeatureRenderer;getFoilBuffer(Lnet/minecraft/client/renderer/rendertype/RenderType;Lcom/mojang/blaze3d/vertex/PoseStack$Pose;)Lcom/mojang/blaze3d/vertex/VertexConsumer;"))
	private VertexConsumer epic$same(ItemFeatureRenderer self, RenderType type, PoseStack.Pose decal, Operation<VertexConsumer> original) {
		if (type != epic$glintType) {
			epic$glint = original.call(self, type, decal);
			epic$glintType = type;
		}
		return epic$glint;
	}
}
