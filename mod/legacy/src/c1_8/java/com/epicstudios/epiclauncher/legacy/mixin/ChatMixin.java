package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.legacy.LegacyGame;
import com.epicstudios.epiclauncher.legacy.Logo;
import net.minecraft.client.gui.hud.ChatHud;
import net.minecraft.text.LiteralText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChatHud.class)
public class ChatMixin {
	@Inject(method = "addMessage(Lnet/minecraft/text/Text;I)V", at = @At("HEAD"), cancellable = true)
	private void epic$repeated(Text message, int id, CallbackInfo ci) {
		String text = Formatting.strip(message.asUnformattedString());
		if (Modules.CHAT.repeated(text)) ci.cancel();
		else LegacyGame.chat(text);
	}

	@ModifyVariable(method = "addMessage(Lnet/minecraft/text/Text;I)V", at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private Text epic$change(Text original) {
		Text message = Logo.chat(original);
		String time = Modules.CHAT.stamp();
		return time == null ? message : new LiteralText(Formatting.DARK_GRAY + time + Formatting.RESET).append(message);
	}
}
