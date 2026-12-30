package com.epicstudios.epiclauncher.client.mixin;

import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.client.mods.Emote;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Emotes: moves the body of players, and of the armor they wear, after Minecraft did. */
@Mixin(HumanoidModel.class)
public class EmoteMixin {
	@Shadow @Final public ModelPart head;
	@Shadow @Final public ModelPart body;
	@Shadow @Final public ModelPart rightArm;
	@Shadow @Final public ModelPart leftArm;
	@Shadow @Final public ModelPart rightLeg;
	@Shadow @Final public ModelPart leftLeg;

	/** How the parts were before an emote moved them. Minecraft doesn't set all of it again by itself. */
	@Unique private float[] epic$before;

	@Unique private ModelPart[] epic$parts() { return new ModelPart[] {head, body, rightArm, leftArm, rightLeg, leftLeg}; }

	@Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V", at = @At("HEAD"))
	private void epic$back(HumanoidRenderState s, CallbackInfo ci) {
		if (epic$before == null) return;
		ModelPart[] parts = epic$parts();
		for (int i = 0; i < parts.length; i++) epic$set(parts[i], epic$before, i * 6);
		epic$before = null;
	}

	@Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V", at = @At("TAIL"))
	private void epic$move(HumanoidRenderState s, CallbackInfo ci) {
		if (!Modules.EMOTES.any() || !(s instanceof AvatarRenderState) || Minecraft.getInstance().level == null) return;
		Entity p = Minecraft.getInstance().level.getEntity(((AvatarRenderState) s).id);
		if (p == null) return;
		float[] to = Modules.EMOTES.pose(p.getUUID());
		if (to == null) return;
		ModelPart[] parts = epic$parts();
		float[] old = new float[Emote.SIZE], now = new float[Emote.SIZE];
		for (int i = 0; i < parts.length; i++) {
			ModelPart m = parts[i];
			float[] is = {m.x, m.y, m.z, m.xRot, m.yRot, m.zRot};
			System.arraycopy(is, 0, old, i * 6, 6);
		}
		epic$before = old;
		for (int i = 0; i < now.length; i++) now[i] = old[i] + (to[i] - old[i]) * to[Emote.SIZE];
		for (int i = 0; i < parts.length; i++) epic$set(parts[i], now, i * 6);
	}

	@Unique
	private static void epic$set(ModelPart m, float[] to, int i) {
		m.x = to[i];
		m.y = to[i + 1];
		m.z = to[i + 2];
		m.xRot = to[i + 3];
		m.yRot = to[i + 4];
		m.zRot = to[i + 5];
	}
}
