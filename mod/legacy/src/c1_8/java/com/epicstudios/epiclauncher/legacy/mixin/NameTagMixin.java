package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.legacy.Logo;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Epic Logo: above players' heads. */
@Mixin(LivingEntityRenderer.class)
public class NameTagMixin {
	@ModifyExpressionValue(method = "method_10256(Lnet/minecraft/entity/LivingEntity;DDD)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/text/Text;asFormattedString()Ljava/lang/String;"))
	private String epic$logo(String name, @Local(argsOnly = true) LivingEntity e) {
		return e instanceof PlayerEntity && Modules.LOGO.head(e.getUuid()) ? Logo.before(name, e.getUuid(), ((PlayerEntity) e).getGameProfile().getName()) : name;
	}
}
