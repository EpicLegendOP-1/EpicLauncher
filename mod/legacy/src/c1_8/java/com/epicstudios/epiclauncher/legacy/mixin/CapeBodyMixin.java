package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.client.Modules;
import com.mojang.blaze3d.platform.GlStateManager;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.feature.CapeFeatureRenderer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Capes stay on the back of a player who leans or turns over in an emote. */
@Mixin(CapeFeatureRenderer.class)
public class CapeBodyMixin {
	@Shadow @Final private PlayerEntityRenderer playerRenderer;
	@Unique private boolean epic$moved;

	@Inject(method = "render(Lnet/minecraft/client/network/AbstractClientPlayerEntity;FFFFFFF)V", at = @At("HEAD"))
	private void epic$with(AbstractClientPlayerEntity p, float a, float b, float c, float d, float e, float f, float g, CallbackInfo ci) {
		epic$moved = Modules.EMOTES.moves(p.getUuid());
		if (!epic$moved) return;
		GlStateManager.pushMatrix();
		playerRenderer.getModel().body.preRender(0.0625f);
	}

	@Inject(method = "render(Lnet/minecraft/client/network/AbstractClientPlayerEntity;FFFFFFF)V", at = @At("RETURN"))
	private void epic$done(AbstractClientPlayerEntity p, float a, float b, float c, float d, float e, float f, float g, CallbackInfo ci) {
		if (epic$moved) GlStateManager.popMatrix();
		epic$moved = false;
	}
}
