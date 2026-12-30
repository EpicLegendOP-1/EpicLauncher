package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.client.mods.Emote;
import net.minecraft.client.render.entity.model.BiPedModel;
import net.minecraft.client.render.model.ModelPart;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Emotes: moves the body of players, and of the armor they wear, after Minecraft did. pivot is the joint, pos the turns. */
@Mixin(BiPedModel.class)
public class EmoteMixin {
	@Shadow public ModelPart head;
	@Shadow public ModelPart hat;
	@Shadow public ModelPart body;
	@Shadow public ModelPart field_1476;
	@Shadow public ModelPart field_1477;
	@Shadow public ModelPart field_1478;
	@Shadow public ModelPart field_1479;
	/** How the parts were before an emote moved them. Minecraft doesn't set all of it again by itself. */
	@Unique private float[] epic$before;

	@Unique private ModelPart[] epic$parts() { return new ModelPart[] {head, body, field_1476, field_1477, field_1478, field_1479}; }

	@Inject(method = "setAngles", at = @At("HEAD"))
	private void epic$back(float a, float b, float c, float d, float e, float f, Entity p, CallbackInfo ci) {
		if (epic$before == null) return;
		ModelPart[] parts = epic$parts();
		for (int i = 0; i < parts.length; i++) epic$set(parts[i], epic$before, i * 6);
		epic$set(hat, epic$before, 0);
		epic$before = null;
	}

	@Inject(method = "setAngles", at = @At("TAIL"))
	private void epic$move(float a, float b, float c, float d, float e, float f, Entity p, CallbackInfo ci) {
		if (!Modules.EMOTES.any() || !(p instanceof PlayerEntity)) return;
		float[] to = Modules.EMOTES.pose(p.getUuid());
		if (to == null) return;
		ModelPart[] parts = epic$parts();
		float[] old = new float[Emote.SIZE], now = new float[Emote.SIZE];
		for (int i = 0; i < parts.length; i++) {
			ModelPart m = parts[i];
			float[] is = {m.pivotX, m.pivotY, m.pivotZ, m.posX, m.posY, m.posZ};
			System.arraycopy(is, 0, old, i * 6, 6);
		}
		epic$before = old;
		for (int i = 0; i < now.length; i++) now[i] = old[i] + (to[i] - old[i]) * to[Emote.SIZE];
		for (int i = 0; i < parts.length; i++) epic$set(parts[i], now, i * 6);
		epic$set(hat, now, 0);
	}

	@Unique
	private static void epic$set(ModelPart m, float[] to, int i) {
		m.pivotX = to[i];
		m.pivotY = to[i + 1];
		m.pivotZ = to[i + 2];
		m.posX = to[i + 3];
		m.posY = to[i + 4];
		m.posZ = to[i + 5];
	}
}
