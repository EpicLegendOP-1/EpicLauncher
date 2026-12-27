package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.client.Modules;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Nametags: which players have a name above their head. */
@Mixin(LivingEntityRenderer.class)
public class NametagsMixin {
	@ModifyReturnValue(method = "hasLabel(Lnet/minecraft/entity/LivingEntity;)Z", at = @At("RETURN"))
	private boolean epic$shows(boolean normal, LivingEntity e) {
		return e instanceof PlayerEntity ? Modules.NAMETAGS.shows(normal, e == MinecraftClient.getInstance().player, e.isInvisible()) : normal;
	}
}
