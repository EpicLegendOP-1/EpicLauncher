package com.epicstudios.epiclauncher.client.mixin;

import com.epicstudios.epiclauncher.client.Modules;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Shield Fix: the game forgets the shield of other players while the server still says that they block. */
@Mixin(LivingEntity.class)
public abstract class ShieldMixin {
	@Shadow protected ItemStack useItem;
	@Shadow protected int useItemRemaining;

	@Shadow public abstract boolean isUsingItem();

	@Shadow public abstract InteractionHand getUsedItemHand();

	@Shadow public abstract ItemStack getItemInHand(InteractionHand hand);

	@Inject(method = "tick", at = @At("TAIL"))
	private void epic$shield(CallbackInfo ci) {
		if (!((Object) this instanceof RemotePlayer) || !isUsingItem() || !Modules.SHIELD_FIX.enabled()) return;
		ItemStack held = getItemInHand(getUsedItemHand());
		if (held.getItem() != Items.SHIELD || held == useItem && useItemRemaining > 0) return;
		useItem = held;
		if (useItemRemaining <= 0) useItemRemaining = 72000;
	}
}
