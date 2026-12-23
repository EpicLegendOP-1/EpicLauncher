package com.epicstudios.epiclauncher.client.mixin;

import com.epicstudios.epiclauncher.client.Modules;
import java.util.function.Supplier;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.storage.WritableLevelData;
import org.spongepowered.asm.mixin.Mixin;

/** Time Changer: where the sun and moon are drawn; the clock of the world itself stays as it is. */
@Mixin(ClientLevel.class)
public abstract class TimeMixin extends Level {
	protected TimeMixin(WritableLevelData data, ResourceKey<Level> id, DimensionType type, Supplier<ProfilerFiller> profiler, boolean client, boolean debug, long seed) {
		super(data, id, type, profiler, client, debug, seed);
	}

	@Override
	public long dayTime() {
		return Modules.TIME.time(getDayTime());
	}
}
