package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.legacy.Items;
import net.minecraft.client.render.item.ItemRenderer;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.item.ItemStack;
import net.minecraft.resource.ResourceManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemRenderer.class)
public class ItemShapesMixin {
	@Shadow
	private void renderBakedItemModel(BakedModel model, int color, ItemStack stack) {}

	@Inject(method = "renderBakedItemModel(Lnet/minecraft/client/render/model/BakedModel;ILnet/minecraft/item/ItemStack;)V", at = @At("HEAD"), cancellable = true)
	private void epic$kept(BakedModel model, int color, ItemStack stack, CallbackInfo ci) {
		if (Items.draw(model, color, () -> renderBakedItemModel(model, color, stack))) ci.cancel();
	}

	@Inject(method = "reload(Lnet/minecraft/resource/ResourceManager;)V", at = @At("HEAD"))
	private void epic$reload(ResourceManager resources, CallbackInfo ci) { Items.clear(); }
}
