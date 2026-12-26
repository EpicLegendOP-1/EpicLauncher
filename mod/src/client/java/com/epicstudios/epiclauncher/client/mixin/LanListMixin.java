package com.epicstudios.epiclauncher.client.mixin;

import com.epicstudios.epiclauncher.client.Friends;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.server.LanServer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Shows the worlds that friends opened to LAN in the Multiplayer screen, next to those in the home network. */
@Mixin(targets = "net.minecraft.client.server.LanServerDetection$LanServerList")
public class LanListMixin {
	@Shadow @Final private List<LanServer> servers;
	/** The friends' worlds that are in the list now. */
	@Unique private String epic$shown = "";

	/** The screen asks this in every tick; null means that nothing changed. */
	@Inject(method = "takeDirtyServers", at = @At("RETURN"), cancellable = true)
	private void epic$friends(CallbackInfoReturnable<List<LanServer>> cir) {
		List<LanServer> all = new ArrayList<>(servers);
		StringBuilder now = new StringBuilder();
		for (String[] w : Friends.worlds()) {
			all.add(new LanServer(w[0], w[1]));
			now.append(w[0]).append(w[1]).append('\n');
		}
		if (cir.getReturnValue() == null && now.toString().equals(epic$shown)) return;
		epic$shown = now.toString();
		cir.setReturnValue(all);
	}
}
