package com.epicstudios.epiclauncher.client.mixin;

import com.epicstudios.epiclauncher.client.Modules;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Weather Changer (only what the player sees, never the server's world). */
@Mixin(Level.class)
public class LevelMixin {
	@ModifyReturnValue(method = "getRainLevel", at = @At("RETURN"))
	private float epic$rain(float v) {
		return (Object) this instanceof ClientLevel ? Modules.WEATHER.rain(v) : v;
	}

	@ModifyReturnValue(method = "getThunderLevel", at = @At("RETURN"))
	private float epic$thunder(float v) {
		return (Object) this instanceof ClientLevel ? Modules.WEATHER.thunder(v) : v;
	}
}
