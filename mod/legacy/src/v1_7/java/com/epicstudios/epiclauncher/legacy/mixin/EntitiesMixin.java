package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.client.mods.UtilityMods.FpsBoost;
import com.epicstudios.epiclauncher.legacy.LegacyGame;
import com.epicstudios.epiclauncher.legacy.LegacyReplay;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.texture.TextureManager;
import net.minecraft.client.render.entity.EntityRenderDispatcher;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.decoration.AbstractDecorationEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** FPS Boost skips small entities that are far away; name tags face the Freelook camera. */
@Mixin(EntityRenderDispatcher.class)
public class EntitiesMixin {
	@Shadow public float yaw;
	@Shadow public float pitch;
	@Shadow public LivingEntity field_6482;

	@Inject(method = "method_1523(Lnet/minecraft/world/World;Lnet/minecraft/client/texture/TextureManager;Lnet/minecraft/client/font/TextRenderer;Lnet/minecraft/entity/LivingEntity;Lnet/minecraft/entity/Entity;Lnet/minecraft/client/option/GameOptions;F)V", at = @At("TAIL"))
	private void epic$look(World world, TextureManager textures, TextRenderer font, LivingEntity camera, Entity target, GameOptions options, float delta, CallbackInfo ci) {
		// otherwise Minecraft leaves out the player itself, or gives it a name tag
		if (LegacyReplay.freeCamera() != null) field_6482 = MinecraftClient.getInstance().field_3805;
		if (!Modules.FREELOOK.active()) return;
		yaw = Modules.FREELOOK.yaw();
		pitch = Modules.FREELOOK.pitch();
	}

	@Inject(method = "renderEntity", at = @At("HEAD"), cancellable = true)
	private void epic$skip(Entity e, float delta, CallbackInfoReturnable<Boolean> cir) {
		if (Modules.BOOST.enabled() && epic$small(e, EntityRenderDispatcher.CAMERA_X, EntityRenderDispatcher.CAMERA_Y, EntityRenderDispatcher.CAMERA_Z)) cir.setReturnValue(false);
	}

	@Unique
	private static boolean epic$small(Entity e, double x, double y, double z) {
		int kind;
		if (e instanceof ItemEntity) kind = FpsBoost.ITEM;
		else if (e instanceof AbstractDecorationEntity) kind = FpsBoost.DECORATION;
		else if (e instanceof MobEntity && e.width <= 2.5f && !LegacyGame.ridden(e)) kind = FpsBoost.MOB; // big mobs and mounts stay visible
		else return false;
		return Modules.BOOST.skip(kind, e.x - x, e.y - y, e.z - z);
	}
}
