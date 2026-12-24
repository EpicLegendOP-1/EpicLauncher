package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.legacy.Shapes;
import java.util.List;
import net.minecraft.client.render.ModelBox;
import net.minecraft.client.render.model.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Mixin(ModelPart.class)
public class PartMixin implements Shapes.Part {
	@Shadow public List<ModelBox> cuboids;
	@Unique private float[] epic$corners;
	@Unique private int epic$boxes = -1;

	/** Like Minecraft, which keeps the size of the first time. */
	@Override
	public float[] epic$corners(float scale) {
		if (epic$boxes != cuboids.size()) {
			epic$boxes = cuboids.size();
			epic$corners = Shapes.corners((ModelPart) (Object) this, scale);
		}
		return epic$corners;
	}
}
