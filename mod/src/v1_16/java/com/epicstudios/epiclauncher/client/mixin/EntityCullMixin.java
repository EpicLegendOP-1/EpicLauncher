package com.epicstudios.epiclauncher.client.mixin;

import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.client.mods.UtilityMods.FpsBoost;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** FPS Boost: skips small entities that are far away. */
@Mixin(EntityRenderDispatcher.class)
public class EntityCullMixin {
	@Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
	private void epic$skip(CallbackInfoReturnable<Boolean> cir, @Local(argsOnly = true) Entity entity,
		@Local(argsOnly = true, ordinal = 0) double x, @Local(argsOnly = true, ordinal = 1) double y, @Local(argsOnly = true, ordinal = 2) double z) {
		if (Modules.BOOST.enabled() && epic$small(entity, x, y, z)) cir.setReturnValue(false);
	}

	@Unique
	private static boolean epic$small(Entity e, double x, double y, double z) {
		int kind;
		if (e instanceof ItemEntity) kind = FpsBoost.ITEM;
		else if (e instanceof ArmorStand || e instanceof HangingEntity) kind = FpsBoost.DECORATION;
		else if (e instanceof Mob && e.getBbWidth() <= 2.5f && !e.isVehicle()) kind = FpsBoost.MOB; // big mobs and mounts stay visible
		else return false;
		return Modules.BOOST.skip(kind, e.getX() - x, e.getY() - y, e.getZ() - z);
	}
}
