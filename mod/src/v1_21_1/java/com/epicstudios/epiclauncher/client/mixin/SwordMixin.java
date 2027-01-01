package com.epicstudios.epiclauncher.client.mixin;

import com.epicstudios.epiclauncher.client.Modules;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.ArmedModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The sword of an emote: first it stands in the ground, then it goes where the emote has it instead of where the arm is. */
@Mixin(ItemInHandLayer.class)
public class SwordMixin {
	/** The sword of the player who is being drawn, or null. */
	@Unique private float[] epic$sword;

	@Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V", at = @At("HEAD"))
	private void epic$look(PoseStack pose, MultiBufferSource to, int light, LivingEntity p, float a, float b, float c, float d, float e, float f, CallbackInfo ci) {
		epic$sword = Modules.EMOTES.any() && p instanceof Player ? Modules.EMOTES.sword(p.getUUID()) : null;
	}

	@Redirect(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;getMainHandItem()Lnet/minecraft/world/item/ItemStack;"))
	private ItemStack epic$main(LivingEntity p) { return epic$sword == null ? p.getMainHandItem() : epic$held(p.getMainArm() == HumanoidArm.RIGHT); }

	@Redirect(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;getOffhandItem()Lnet/minecraft/world/item/ItemStack;"))
	private ItemStack epic$other(LivingEntity p) { return epic$sword == null ? p.getOffhandItem() : epic$held(p.getMainArm() != HumanoidArm.RIGHT); }

	@Unique private ItemStack epic$held(boolean right) { return right ? new ItemStack(epic$sword[7] > 0 ? Items.NETHER_STAR : Items.DIAMOND_SWORD) : ItemStack.EMPTY; }

	@Redirect(method = "renderArmWithItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/ArmedModel;translateToHand(Lnet/minecraft/world/entity/HumanoidArm;Lcom/mojang/blaze3d/vertex/PoseStack;)V"))
	private void epic$place(ArmedModel model, HumanoidArm arm, PoseStack pose) {
		float[] to = epic$sword;
		if (to == null || arm != HumanoidArm.RIGHT || !(model instanceof HumanoidModel)) {
			model.translateToHand(arm, pose);
			return;
		}
		ModelPart m = ((HumanoidModel<?>) model).rightArm;
		float x = m.x, y = m.y, z = m.z, a = m.xRot, b = m.yRot, c = m.zRot;
		m.x = to[0];
		m.y = to[1];
		m.z = to[2];
		m.xRot = to[3];
		m.yRot = to[4];
		m.zRot = to[5];
		m.translateAndRotate(pose);
		m.x = x;
		m.y = y;
		m.z = z;
		m.xRot = a;
		m.yRot = b;
		m.zRot = c;
		pose.scale(to[6], to[6], to[6]);
	}
}
