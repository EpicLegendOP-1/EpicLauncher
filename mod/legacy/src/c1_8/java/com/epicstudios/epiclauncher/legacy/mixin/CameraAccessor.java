package com.epicstudios.epiclauncher.legacy.mixin;

import java.nio.FloatBuffer;
import net.minecraft.client.render.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Camera.class)
public interface CameraAccessor {
	@Accessor("MODEL_MATRIX") static FloatBuffer epic$model() { throw new AssertionError(); }

	@Accessor("PROJECTION_MATRIX") static FloatBuffer epic$projection() { throw new AssertionError(); }
}
