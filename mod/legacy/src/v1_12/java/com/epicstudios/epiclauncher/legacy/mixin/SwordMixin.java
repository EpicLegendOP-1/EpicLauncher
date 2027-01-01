package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.client.Modules;
import com.mojang.blaze3d.platform.GlStateManager;
import net.minecraft.client.gui.screen.options.HandOption;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.feature.HeldItemRenderer;
import net.minecraft.client.render.entity.model.BiPedModel;
import net.minecraft.client.render.model.ModelPart;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The sword of an emote: first it stands in the ground, then it goes where the emote has it instead of where the arm is. */
@Mixin(HeldItemRenderer.class)
public class SwordMixin {
	@Shadow @Final protected LivingEntityRenderer<?> entityRenderer;
	/** The sword of the player who is being drawn, or null. */
	@Unique private float[] epic$sword;

	@Inject(method = "render", at = @At("HEAD"))
	private void epic$look(LivingEntity p, float a, float b, float c, float d, float e, float f, float g, CallbackInfo ci) {
		epic$sword = Modules.EMOTES.any() && p instanceof PlayerEntity ? Modules.EMOTES.sword(p.getUuid()) : null;
	}

	@Redirect(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/LivingEntity;getMainHandStack()Lnet/minecraft/item/ItemStack;"))
	private ItemStack epic$main(LivingEntity p) { return epic$sword == null ? p.getMainHandStack() : epic$held(p.getDurability() == HandOption.RIGHT); }

	@Redirect(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/LivingEntity;getOffHandStack()Lnet/minecraft/item/ItemStack;"))
	private ItemStack epic$other(LivingEntity p) { return epic$sword == null ? p.getOffHandStack() : epic$held(p.getDurability() != HandOption.RIGHT); }

	@Unique private ItemStack epic$held(boolean right) { return right ? new ItemStack(epic$sword[7] > 0 ? Items.NETHER_STAR : Items.DIAMOND_SWORD) : ItemStack.EMPTY; }

	/** Moves everything to the hand; getDurability is the main arm, the names are wrong here. */
	@Inject(method = "method_13883", at = @At("HEAD"), cancellable = true)
	private void epic$place(HandOption hand, CallbackInfo ci) {
		float[] to = epic$sword;
		if (to == null || hand != HandOption.RIGHT || !(entityRenderer.getModel() instanceof BiPedModel)) return;
		ci.cancel();
		ModelPart m = ((BiPedModel) entityRenderer.getModel()).rightArm;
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
