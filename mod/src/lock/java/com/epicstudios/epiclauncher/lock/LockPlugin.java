package com.epicstudios.epiclauncher.lock;

import java.util.List;
import java.util.Set;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/** Every mixin config uses this. Mixins named Locked... are only for a locked mod, all others only for an unlocked one. */
public final class LockPlugin implements IMixinConfigPlugin {
	@Override public void onLoad(String mixinPackage) {}

	@Override public String getRefMapperConfig() { return null; }

	@Override
	public boolean shouldApplyMixin(String target, String mixin) {
		return mixin.substring(mixin.lastIndexOf('.') + 1).startsWith("Locked") != Lock.open();
	}

	@Override public void acceptTargets(Set<String> mine, Set<String> others) {}

	@Override public List<String> getMixins() { return null; }

	@Override public void preApply(String target, ClassNode node, String mixin, IMixinInfo info) {}

	@Override public void postApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
}
