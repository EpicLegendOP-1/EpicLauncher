package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.client.Friends;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.network.LanServerQueryManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Shows the worlds that friends opened to LAN in the Multiplayer screen, next to those in the home network. */
@Mixin(LanServerQueryManager.LanServerEntryList.class)
public class LanListMixin {
	/** The friends' worlds that are in the list now. */
	@Unique private String epic$shown = "";

	/** The screen asks this in every tick, and reads the list when it is true. */
	@Inject(method = "needsUpdate", at = @At("RETURN"), cancellable = true)
	private void epic$changed(CallbackInfoReturnable<Boolean> cir) {
		StringBuilder now = new StringBuilder();
		for (String[] w : Friends.worlds()) now.append(w[0]).append(w[1]).append('\n');
		if (now.toString().equals(epic$shown)) return;
		epic$shown = now.toString();
		cir.setReturnValue(true);
	}

	@Inject(method = "getServers", at = @At("RETURN"), cancellable = true)
	private void epic$friends(CallbackInfoReturnable<List<LanServerQueryManager.LanServerInfo>> cir) {
		List<LanServerQueryManager.LanServerInfo> all = new ArrayList<LanServerQueryManager.LanServerInfo>(cir.getReturnValue());
		for (String[] w : Friends.worlds()) all.add(new LanServerQueryManager.LanServerInfo(w[0], w[1]));
		cir.setReturnValue(all);
	}
}
