package com.epicstudios.epiclauncher.client.mixin.upsky;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.blaze3d.pipeline.RenderTarget;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SkyRenderer;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The sky remembers the picture it was made with; this gives it the one the rest of the world is drawn into. */
@Mixin(SkyRenderer.class)
public class SkyRendererMixin {
	@ModifyExpressionValue(method = "*", at = @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/SkyRenderer;renderTarget:Lcom/mojang/blaze3d/pipeline/RenderTarget;", opcode = Opcodes.GETFIELD))
	private RenderTarget epic$worldTarget(RenderTarget made) {
		return Minecraft.getInstance().gameRenderer.mainRenderTarget();
	}
}
