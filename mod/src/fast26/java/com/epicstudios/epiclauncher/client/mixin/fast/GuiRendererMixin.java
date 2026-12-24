package com.epicstudios.epiclauncher.client.mixin.fast;

import com.epicstudios.epiclauncher.platform.FastHud;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.List;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.renderer.StagedVertexBuffer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Leaves the buffers of the finished HUD alone for as long as FastHud draws them again. */
@Mixin(GuiRenderer.class)
public abstract class GuiRendererMixin {
	@Shadow @Final private List<?> draws;
	@Shadow @Final private StagedVertexBuffer vertexBuffer;

	@Shadow private void draw() {}

	@Inject(method = "render", at = @At("HEAD"), cancellable = true)
	private void epic$again(CallbackInfo ci) {
		if (FastHud.repeating()) {
			draw();
			ci.cancel();
		} else if (FastHud.release()) {
			vertexBuffer.endFrame();
			draws.clear();
		}
	}

	@WrapOperation(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/StagedVertexBuffer;endDraw()V"))
	private void epic$keepDraws(StagedVertexBuffer b, Operation<Void> end) {
		if (!FastHud.keeping()) end.call(b);
	}

	@WrapOperation(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/StagedVertexBuffer;endFrame()V"))
	private void epic$keepBuffers(StagedVertexBuffer b, Operation<Void> end) {
		if (!FastHud.keeping()) end.call(b);
	}

	@WrapOperation(method = "render", at = @At(value = "INVOKE", target = "Ljava/util/List;clear()V"))
	private void epic$keepList(List<?> list, Operation<Void> clear) {
		if (FastHud.keeping()) FastHud.keep(list);
		else clear.call(list);
	}

	/** Items that were not drawn in a frame lose their place in the item picture, so frames that repeat don't count. */
	@Inject(method = "endFrame", at = @At("HEAD"), cancellable = true)
	private void epic$sameItems(CallbackInfo ci) {
		if (FastHud.repeating()) ci.cancel();
	}
}
