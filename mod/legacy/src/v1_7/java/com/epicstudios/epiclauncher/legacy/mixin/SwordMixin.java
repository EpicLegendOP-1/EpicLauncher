package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.client.Modules;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.model.BiPedModel;
import net.minecraft.client.render.model.ModelPart;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.Slice;

/**
 * Two things that emotes need here: the sword that first stands in the ground and then goes where the emote has it instead of
 * where the arm is, and capes that stay on the back of a player who leans or turns over.
 */
@Mixin(PlayerEntityRenderer.class)
public class SwordMixin {
	@Shadow private BiPedModel field_2133;

	@Redirect(method = "method_1582(Lnet/minecraft/client/network/AbstractClientPlayerEntity;F)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/player/PlayerInventory;getMainHandStack()Lnet/minecraft/item/ItemStack;"))
	private ItemStack epic$held(PlayerInventory i, AbstractClientPlayerEntity p, float delta) {
		float[] to = Modules.EMOTES.sword(p.getUuid());
		return to == null ? i.getMainHandStack() : new ItemStack(to[7] > 0 ? Items.NETHER_STAR : Items.DIAMOND_SWORD);
	}

	@Redirect(method = "method_1582(Lnet/minecraft/client/network/AbstractClientPlayerEntity;F)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/model/ModelPart;preRender(F)V"))
	private void epic$place(ModelPart m, float scale, AbstractClientPlayerEntity p, float delta) {
		float[] to = m == field_2133.field_1476 ? Modules.EMOTES.sword(p.getUuid()) : null;
		if (to == null) {
			m.preRender(scale);
			return;
		}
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
		GL11.glScalef(to[6], to[6], to[6]);
	}

	@Redirect(method = "method_1582(Lnet/minecraft/client/network/AbstractClientPlayerEntity;F)V", at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL11;glTranslatef(FFF)V", ordinal = 0, remap = false),
		slice = @Slice(from = @At(value = "INVOKE", target = "Lnet/minecraft/client/network/AbstractClientPlayerEntity;canRenderCapeTexture()Z")))
	private void epic$cape(float x, float y, float z, AbstractClientPlayerEntity p, float delta) {
		if (Modules.EMOTES.moves(p.getUuid())) field_2133.body.preRender(0.0625f);
		GL11.glTranslatef(x, y, z);
	}
}
