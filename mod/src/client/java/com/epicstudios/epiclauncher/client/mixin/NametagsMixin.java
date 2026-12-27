package com.epicstudios.epiclauncher.client.mixin;

import com.epicstudios.epiclauncher.client.Modules;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Nametags: which players have a name above their head. */
@Mixin(LivingEntityRenderer.class)
public class NametagsMixin {
	@ModifyReturnValue(method = "shouldShowName(Lnet/minecraft/world/entity/LivingEntity;D)Z", at = @At("RETURN"))
	private boolean epic$shows(boolean normal, LivingEntity e, double distance) {
		return e instanceof Player ? Modules.NAMETAGS.shows(normal, e == Minecraft.getInstance().player, e.isInvisible()) : normal;
	}
}
