package com.epicstudios.epiclauncher.lock.mixin;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Leaves Epic Client out of Mod Menu's list: it is part of the launcher, not a mod the player added. */
@Pseudo
@Mixin(targets = {
	"com.terraformersmc.modmenu.ModMenu",
	"io.github.prospector.modmenu.ModMenu", // Minecraft 1.14 - 1.16
	"io.github.prospector.modmenu.gui.ModListScreen",
	"io.github.prospector.modmenu.gui.ModListWidget"
}, remap = false)
public class ModMenuMixin {
	@Redirect(method = "*", at = @At(value = "INVOKE", target = "Lnet/fabricmc/loader/api/FabricLoader;getAllMods()Ljava/util/Collection;", remap = false), require = 0, remap = false)
	private static Collection<ModContainer> epic$hide(FabricLoader loader) {
		List<ModContainer> mods = new ArrayList<>(loader.getAllMods());
		mods.removeIf(m -> m.getMetadata().getId().equals("epiclauncher"));
		return mods;
	}
}
