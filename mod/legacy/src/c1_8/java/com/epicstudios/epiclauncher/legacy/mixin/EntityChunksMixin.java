package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.legacy.Speed;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.world.ClientWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Every frame the game searches all visible sections for mobs, chests and signs; each section is asked once per tick. */
@Mixin(WorldRenderer.class)
public class EntityChunksMixin {
	@Shadow private ClientWorld world;
	@Shadow private int ticks;

	@Unique private final List<Object> epic$mobs = new ArrayList<Object>(), epic$blocks = new ArrayList<Object>();
	@Unique private List<?> epic$from;
	@Unique private int epic$at;

	@Redirect(method = "renderEntities", at = @At(value = "INVOKE", target = "Ljava/util/List;iterator()Ljava/util/Iterator;", ordinal = 0, remap = false))
	private Iterator<?> epic$withMobs(List<?> visible) {
		if (!Speed.on()) return visible.iterator();
		if (visible != epic$from || ticks != epic$at) {
			epic$from = visible;
			epic$at = ticks;
			epic$mobs.clear();
			epic$blocks.clear();
			for (int i = 0, n = visible.size(); i < n; i++) {
				Object o = visible.get(i);
				int holds = ((Speed.Holder) ((ChunkInfoAccessor) o).epic$chunk()).epic$holds(world, ticks);
				if ((holds & 1) != 0) epic$mobs.add(o);
				if ((holds & 2) != 0) epic$blocks.add(o);
			}
		}
		return epic$mobs.iterator();
	}

	@Redirect(method = "renderEntities", at = @At(value = "INVOKE", target = "Ljava/util/List;iterator()Ljava/util/Iterator;", ordinal = 1, remap = false))
	private Iterator<?> epic$withBlocks(List<?> visible) { return visible == epic$from && Speed.on() ? epic$blocks.iterator() : visible.iterator(); }
}
