package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.legacy.Shapes;
import net.minecraft.client.render.entity.model.ArmorStandEntityModel;
import net.minecraft.client.render.entity.model.BiPedModel;
import net.minecraft.client.render.entity.model.ChickenEntityModel;
import net.minecraft.client.render.entity.model.CreeperEntityModel;
import net.minecraft.client.render.entity.model.IronGolemEntityModel;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.model.QuadruPedEntityModel;
import net.minecraft.client.render.entity.model.SnowmanEntityModel;
import net.minecraft.client.render.entity.model.SpiderEntityModel;
import net.minecraft.client.render.entity.model.VillagerEntityModel;
import net.minecraft.client.render.model.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** These draw their parts one after the other; nothing but the place changes in between, and only after popMatrix. */
@Mixin({ArmorStandEntityModel.class, BiPedModel.class, ChickenEntityModel.class, CreeperEntityModel.class, IronGolemEntityModel.class,
	PlayerEntityModel.class, QuadruPedEntityModel.class, SnowmanEntityModel.class, SpiderEntityModel.class, VillagerEntityModel.class})
public class ShapesMixin {
	private static final String RENDER = "render(Lnet/minecraft/entity/Entity;FFFFFF)V";

	@Redirect(method = RENDER, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/model/ModelPart;render(F)V"))
	private void epic$add(ModelPart part, float scale) { Shapes.add(part, scale); }

	@Inject(method = RENDER, at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/platform/GlStateManager;popMatrix()V"), require = 0)
	private void epic$place(CallbackInfo ci) { Shapes.flush(); }

	@Inject(method = RENDER, at = @At("RETURN"))
	private void epic$draw(CallbackInfo ci) { Shapes.flush(); }
}
