package com.epicstudios.epiclauncher.client.mixin;

import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.platform.LogoText;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Epic Logo: above players' heads. */
@Mixin(EntityRenderer.class)
public class NameTagMixin {
	@ModifyReturnValue(method = "getNameTag", at = @At("RETURN"))
	private Component epic$logo(Component name, Entity e) {
		return name != null && e instanceof Player && Modules.LOGO.head(e.getUUID()) ? LogoText.before(name, e.getUUID(), e.getScoreboardName()) : name;
	}
}
