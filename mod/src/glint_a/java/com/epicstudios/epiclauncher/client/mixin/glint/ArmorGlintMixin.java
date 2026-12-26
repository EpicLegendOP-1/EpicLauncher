package com.epicstudios.epiclauncher.client.mixin.glint;

import com.epicstudios.epiclauncher.platform.FarDetail;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.layers.EquipmentLayerRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** 26.2 draws enchanted armor a second time for its shine. Far away that is left out, see FarDetail. */
@Mixin(EquipmentLayerRenderer.class)
public class ArmorGlintMixin {
	@ModifyExpressionValue(method = "renderLayers(Lnet/minecraft/client/resources/model/EquipmentClientInfo$LayerType;Lnet/minecraft/resources/ResourceKey;Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lnet/minecraft/world/item/ItemStack;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/resources/Identifier;II)V",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;hasFoil()Z"))
	private boolean epic$near(boolean foil, @Local(argsOnly = true) PoseStack pose) {
		return foil && !FarDetail.far(pose.last().pose());
	}
}
