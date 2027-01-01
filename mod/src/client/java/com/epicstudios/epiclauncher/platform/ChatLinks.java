package com.epicstudios.epiclauncher.platform;

import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;

/** Words in the chat that can be clicked. */
final class ChatLinks {
	private ChatLinks() {}

	static Style link(Style s, String command, Component hint) {
		return s.withClickEvent(new ClickEvent.RunCommand(command)).withHoverEvent(new HoverEvent.ShowText(hint));
	}
}
