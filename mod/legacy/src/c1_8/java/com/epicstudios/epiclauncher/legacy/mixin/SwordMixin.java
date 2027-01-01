package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.client.Modules;
import com.mojang.blaze3d.platform.GlStateManager;
import net.minecraft.client.render.entity.feature.HeldItemRenderer;
import net.minecraft.client.render.entity.model.BiPedModel;
import net.minecraft.client.render.model.ModelPart;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The sword of an emote: first it stands in the ground, then it goes where the emote has it instead of where the arm is. */
@Mixin(HeldItemRenderer.class)
public class SwordMixin {
	/** The sword of the player who is being drawn, or null. */
	@Unique private float[] epic$sword;

	@Inject(method = "render", at = @At("HEAD"))
	private void epic$look(LivingEntity p, float a, float b, float c, float d, float e, float f, float g, CallbackInfo ci) {
		epic$sword = Modules.EMOTES.any() && p instanceof PlayerEntity ? Modules.EMOTES.sword(p.getUuid()) : null;
	}

	@Redirect(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/LivingEntity;getStackInHand()Lnet/minecraft/item/ItemStack;"))
	private ItemStack epic$held(LivingEntity p) { return epic$sword == null ? p.getStackInHand() : new ItemStack(epic$sword[7] > 0 ? Items.NETHER_STAR : Items.DIAMOND_SWORD); }

	@Redirect(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/entity/model/BiPedModel;setArmAngle(F)V"))
	private void epic$place(BiPedModel model, float scale) {
		float[] to = epic$sword;
		if (to == null) {
			model.setArmAngle(scale);
			return;
		}
		ModelPart m = model.rightArm;
		float x = m.pivotX, y = m.pivotY, z = m.pivotZ, a = m.posX, b = m.posY, c = m.posZ;
		m.pivotX = to[0];
		m.pivotY = to[1];
		m.pivotZ = to[2];
		m.posX = to[3];
		m.posY = to[4];
		m.posZ = to[5];
		m.preRender(0.0625f);
		m.pivotX = x;
		m.pivotY = y;
		m.pivotZ = z;
		m.posX = a;
		m.posY = b;
		m.posZ = c;
		GlStateManager.scale(to[6], to[6], to[6]);
	}
}
