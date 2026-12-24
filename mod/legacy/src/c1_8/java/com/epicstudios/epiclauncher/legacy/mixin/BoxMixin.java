package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.legacy.Shapes;
import net.minecraft.client.render.ModelBox;
import net.minecraft.client.util.TexturedQuad;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(ModelBox.class)
public class BoxMixin implements Shapes.Box {
	@Shadow private TexturedQuad[] quads;

	@Override public TexturedQuad[] epic$faces() { return quads; }
}
