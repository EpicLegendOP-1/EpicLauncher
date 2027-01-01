package com.epicstudios.epiclauncher.client.mixin;

import com.epicstudios.epiclauncher.client.Modules;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** While an emote with a sword goes on, the player is drawn with that sword and nothing else in the hands. */
@Mixin(ArmedEntityRenderState.class)
public class SwordItemMixin {
	@Redirect(method = "extractArmedEntityRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;getItemHeldByArm(Lnet/minecraft/world/entity/HumanoidArm;)Lnet/minecraft/world/item/ItemStack;"))
	private static ItemStack epic$sword(LivingEntity p, HumanoidArm arm) {
		float[] to = Modules.EMOTES.any() && p instanceof Player ? Modules.EMOTES.sword(p.getUUID()) : null;
		if (to == null) return p.getItemHeldByArm(arm);
		return arm == HumanoidArm.RIGHT ? new ItemStack(to[7] > 0 ? Items.NETHER_STAR : Items.DIAMOND_SWORD) : ItemStack.EMPTY;
	}
}
