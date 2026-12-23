package com.epicstudios.epiclauncher.legacy.mixin;

import net.minecraft.client.render.Tessellator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Tessellator.class)
public interface TessellatorAccessor {
	@Accessor("array") int[] epic$array();

	@Accessor("vertexCount") int epic$count();

	@Accessor("tessellating") void epic$drawing(boolean on);

	@Invoker("reset") void epic$reset();
}
