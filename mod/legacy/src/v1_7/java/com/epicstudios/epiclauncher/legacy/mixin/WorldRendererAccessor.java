package com.epicstudios.epiclauncher.legacy.mixin;

import java.util.List;
import net.minecraft.client.render.WorldRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(WorldRenderer.class)
public interface WorldRendererAccessor {
	/** Chunks that wait to be built. */
	@Accessor("field_1911") List<?> epic$rebuild();
}
