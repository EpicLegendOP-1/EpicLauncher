package com.epicstudios.epiclauncher.client.mixin.upscale;

import com.epicstudios.epiclauncher.platform.Upscale;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Block textures as sharp as at full resolution, with Vulkan. */
@Mixin(targets = "com.mojang.renderpearl.backend.vulkan.VulkanGpuSampler")
public class VulkanSamplerMixin {
	@ModifyArg(method = "<init>", at = @At(value = "INVOKE", target = "Lorg/lwjgl/vulkan/VkSamplerCreateInfo;mipLodBias(F)Lorg/lwjgl/vulkan/VkSamplerCreateInfo;"))
	private float epic$sharper(float bias) {
		return bias + Upscale.textureBias();
	}
}
