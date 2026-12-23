package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.Watermark;
import com.epicstudios.epiclauncher.client.EpicClient;
import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.client.mods.Sidebar;
import com.epicstudios.epiclauncher.client.mods.VisualMods;
import com.epicstudios.epiclauncher.client.Style;
import com.epicstudios.epiclauncher.client.rewind.Exporter;
import com.epicstudios.epiclauncher.client.rewind.Rewind;
import com.epicstudios.epiclauncher.legacy.GfxImpl;
import com.epicstudios.epiclauncher.legacy.LegacyGame;
import com.epicstudios.epiclauncher.legacy.LegacyReplay;
import com.epicstudios.epiclauncher.legacy.Speed;
import com.mojang.blaze3d.platform.GlStateManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.class_482;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawableHelper;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.util.Window;
import net.minecraft.scoreboard.ScoreboardObjective;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The client's HUD, and the mods that change Minecraft's own. */
@Mixin(InGameHud.class)
public class HudMixin {
	@Inject(method = "render(FZII)V", at = @At("HEAD"), cancellable = true)
	private void epic$replayHud(float delta, boolean screen, int mouseX, int mouseY, CallbackInfo ci) {
		LegacyReplay r = LegacyReplay.active();
		if (r == null || !r.hidesHud() && !Exporter.skipsWorld()) return;
		MinecraftClient.getInstance().gameRenderer.setupHudMatrixMode(); // screens need it too
		ci.cancel();
	}

	@Inject(method = "render(FZII)V", at = @At("TAIL"))
	private void epic$hud(float delta, boolean screen, int mouseX, int mouseY, CallbackInfo ci) {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (mc.options.debugEnabled || mc.options.hudHidden) return;
		GlStateManager.clear(256); // the hotbar's items must not cover ours
		final GfxImpl g = new GfxImpl();
		EpicClient.drawHud(g);
		if (Style.WATERMARK.on() && !Rewind.playing() && !(mc.currentScreen instanceof ChatScreen)) Speed.hud(1, () -> Watermark.draw(g, 3, g.height() - 3, 0.85f));
		g.end();
	}

	/** After the hotbar and its frame comes the crosshair. */
	@Redirect(method = "render(FZII)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/hud/InGameHud;drawTexture(IIIIII)V", ordinal = 2))
	private void epic$crosshair(InGameHud hud, int x, int y, int u, int v, int w, int h) {
		if (!Modules.CROSSHAIR.enabled()) hud.drawTexture(x, y, u, v, w, h);
	}

	@Unique private int epic$ms;

	@Redirect(method = "render(FZII)V", at = @At(value = "FIELD", opcode = Opcodes.GETFIELD, target = "Lnet/minecraft/client/class_482;field_1680:I", ordinal = 0))
	private int epic$latency(class_482 player) { return epic$ms = player.field_1680; }

	/** The bars in the player list; the mod shows the ping as a number, half as big so that it fits. */
	@Redirect(method = "render(FZII)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/hud/InGameHud;drawTexture(IIIIII)V", ordinal = 7))
	private void epic$ping(InGameHud hud, int x, int y, int u, int v, int w, int h) {
		if (!Modules.TAB.enabled()) {
			hud.drawTexture(x, y, u, v, w, h);
			return;
		}
		String s = epic$ms < 0 ? "?" : String.valueOf(Math.min(epic$ms, 9999));
		TextRenderer font = MinecraftClient.getInstance().textRenderer;
		GlStateManager.pushMatrix();
		GlStateManager.translate(x + w, y + 2, 0);
		GlStateManager.scale(0.5f, 0.5f, 1);
		font.draw(s, -font.getStringWidth(s), 0, VisualMods.TabEditor.colour(epic$ms), true);
		GlStateManager.popMatrix();
		GlStateManager.color(1, 1, 1, 1);
	}

	@Inject(method = "renderPumpkinBlur", at = @At("HEAD"), cancellable = true)
	private void epic$pumpkin(CallbackInfo ci) {
		if (Modules.CLEAN_VIEW.enabled() && Modules.CLEAN_VIEW.overlays.on()) ci.cancel();
	}

	@Inject(method = "method_5589", at = @At("HEAD"), cancellable = true)
	private void epic$nausea(CallbackInfo ci) {
		if (LegacyGame.distortion == 0) ci.cancel();
	}

	@Inject(method = "renderVignette", at = @At("HEAD"), cancellable = true)
	private void epic$vignette(CallbackInfo ci) {
		if (!Modules.CLEAN_VIEW.enabled() || !Modules.CLEAN_VIEW.vignette.on()) return;
		GlStateManager.enableDepthTest();
		GlStateManager.blendFuncSeparate(770, 771, 1, 0);
		ci.cancel();
	}

	@Unique private boolean epic$board, epic$boss;

	@Inject(method = "method_4943", at = @At("HEAD"), cancellable = true)
	private void epic$sidebar(ScoreboardObjective o, int height, int width, TextRenderer font, CallbackInfo ci) {
		epic$board = Sidebar.on();
		if (!epic$board) return;
		if (Sidebar.hidden()) {
			ci.cancel();
			return;
		}
		Sidebar.begin();
		GlStateManager.pushMatrix();
		GlStateManager.translate(Sidebar.x(width), Sidebar.y(height), 0);
		GlStateManager.scale(Sidebar.scale(), Sidebar.scale(), 1);
	}

	@Inject(method = "method_4943", at = @At("RETURN"))
	private void epic$sidebarEnd(ScoreboardObjective o, int height, int width, TextRenderer font, CallbackInfo ci) {
		if (!epic$board) return;
		Sidebar.end(DrawableHelper::fill);
		GlStateManager.popMatrix();
	}

	@Redirect(method = "method_4943", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/hud/InGameHud;fill(IIIII)V", ordinal = 0))
	private void epic$sidebarLine(int x0, int y0, int x1, int y1, int color) {
		Sidebar.fill(false, x0, y0, x1, y1, color, DrawableHelper::fill);
	}

	@Redirect(method = "method_4943", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/hud/InGameHud;fill(IIIII)V", ordinal = 1))
	private void epic$sidebarHead(int x0, int y0, int x1, int y1, int color) {
		Sidebar.fill(true, x0, y0, x1, y1, color, DrawableHelper::fill);
	}

	/** The gap below the title. */
	@Redirect(method = "method_4943", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/hud/InGameHud;fill(IIIII)V", ordinal = 2))
	private void epic$sidebarGap(int x0, int y0, int x1, int y1, int color) {
		if (Sidebar.title()) Sidebar.fill(false, x0, y0, x1, y1, color, DrawableHelper::fill);
	}

	@Unique
	private static int epic$sidebarText(TextRenderer font, String s, int x, int y, int color) {
		color = Sidebar.text(color);
		return Sidebar.shadow() ? font.draw(s, x, y, color, true) : font.draw(s, x, y, color);
	}

	@Redirect(method = "method_4943", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/font/TextRenderer;draw(Ljava/lang/String;III)I", ordinal = 0))
	private int epic$names(TextRenderer font, String s, int x, int y, int color) {
		return epic$sidebarText(font, s, x, y, color);
	}

	/** The second text of every line is the red number. */
	@Redirect(method = "method_4943", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/font/TextRenderer;draw(Ljava/lang/String;III)I", ordinal = 1))
	private int epic$numbers(TextRenderer font, String s, int x, int y, int color) {
		return Sidebar.numbers() ? epic$sidebarText(font, s, x, y, color) : x;
	}

	@Redirect(method = "method_4943", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/font/TextRenderer;draw(Ljava/lang/String;III)I", ordinal = 2))
	private int epic$title(TextRenderer font, String s, int x, int y, int color) {
		return Sidebar.title() ? epic$sidebarText(font, s, x, y, color) : x;
	}

	@Inject(method = "renderBossBar", at = @At("HEAD"), cancellable = true)
	private void epic$bossBar(CallbackInfo ci) {
		epic$boss = Modules.BOSS_BAR.enabled();
		if (!epic$boss) return;
		if (Modules.BOSS_BAR.hide.on()) {
			ci.cancel();
			return;
		}
		float s = Modules.BOSS_BAR.size.f();
		MinecraftClient mc = MinecraftClient.getInstance();
		GlStateManager.pushMatrix();
		GlStateManager.translate(new Window(mc, mc.width, mc.height).getWidth() * (1 - s) / 2, Modules.BOSS_BAR.offset.f(), 0);
		GlStateManager.scale(s, s, 1);
	}

	@Inject(method = "renderBossBar", at = @At("RETURN"))
	private void epic$bossBarEnd(CallbackInfo ci) {
		if (epic$boss) GlStateManager.popMatrix();
	}
}
