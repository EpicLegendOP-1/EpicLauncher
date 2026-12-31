package com.epicstudios.epiclauncher.client.mixin;

import com.epicstudios.epiclauncher.client.Modules;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ArmedModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** The sword of an emote: first it stands in the ground, then it goes where the emote has it instead of where the arm is. */
@Mixin(ItemInHandLayer.class)
public class SwordMixin {
	@Redirect(method = "submitArmWithItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/ArmedModel;translateToHand(Lnet/minecraft/client/renderer/entity/state/EntityRenderState;Lnet/minecraft/world/entity/HumanoidArm;Lcom/mojang/blaze3d/vertex/PoseStack;)V"))
	private void epic$place(ArmedModel<EntityRenderState> model, EntityRenderState s, HumanoidArm arm, PoseStack pose) {
		float[] to = arm == HumanoidArm.RIGHT && model instanceof HumanoidModel ? epic$sword(s) : null;
		if (to == null) {
			model.translateToHand(s, arm, pose);
			return;
		}
		HumanoidModel<?> body = (HumanoidModel<?>) model;
		body.root().translateAndRotate(pose);
		ModelPart m = body.rightArm;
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

	@Unique
	private static float[] epic$sword(EntityRenderState s) {
		if (!Modules.EMOTES.any() || !(s instanceof AvatarRenderState) || Minecraft.getInstance().level == null) return null;
		Entity p = Minecraft.getInstance().level.getEntity(((AvatarRenderState) s).id);
		return p == null ? null : Modules.EMOTES.sword(p.getUUID());
	}
}
