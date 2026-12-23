package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.client.Modules;
import net.minecraft.entity.player.OtherClientPlayerEntity;
import net.minecraft.util.Hand;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Shield Fix: the game forgets the shield of other players while the server still says that they block. */
@Mixin(LivingEntity.class)
public abstract class ShieldMixin {
	@Shadow protected ItemStack field_14546;
	@Shadow protected int field_14547;

	@Shadow public abstract boolean method_13061();

	@Shadow public abstract Hand method_13062();

	@Shadow public abstract ItemStack getStackInHand(Hand hand);

	@Inject(method = "tick", at = @At("TAIL"))
	private void epic$shield(CallbackInfo ci) {
		if (!((Object) this instanceof OtherClientPlayerEntity) || !method_13061() || !Modules.SHIELD_FIX.enabled()) return;
		ItemStack held = getStackInHand(method_13062());
		if (held.getItem() != Items.SHIELD || held == field_14546 && field_14547 > 0) return;
		field_14546 = held;
		if (field_14547 <= 0) field_14547 = 72000;
	}
}
