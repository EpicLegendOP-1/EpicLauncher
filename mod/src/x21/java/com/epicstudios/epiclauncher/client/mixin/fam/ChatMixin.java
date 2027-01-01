package com.epicstudios.epiclauncher.client.mixin.fam;

import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.platform.LogoText;
import com.epicstudios.epiclauncher.platform.ModernGame;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChatComponent.class)
public class ChatMixin {
	@Inject(method = "addMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/MessageSignature;Lnet/minecraft/client/GuiMessageTag;)V", at = @At("HEAD"), cancellable = true)
	private void epic$repeated(CallbackInfo ci, @Local(argsOnly = true) Component message) {
		String text = message.getString();
		if (Modules.CHAT.repeated(text)) ci.cancel();
		else ModernGame.chat(text);
	}

	@ModifyVariable(method = "addMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/MessageSignature;Lnet/minecraft/client/GuiMessageTag;)V", at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private Component epic$change(Component original) {
		Component message = LogoText.chat(original);
		String time = Modules.CHAT.stamp();
		return time == null ? message : Component.literal(time).withStyle(ChatFormatting.DARK_GRAY).append(Component.empty().withStyle(ChatFormatting.WHITE).append(message));
	}
}
