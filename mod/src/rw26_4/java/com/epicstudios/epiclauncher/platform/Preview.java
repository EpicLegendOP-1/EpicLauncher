package com.epicstudios.epiclauncher.platform;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import java.nio.ByteBuffer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.lwjgl.system.MemoryUtil;

/** The small picture of the video that plays while it is exported. */
final class Preview {
	private static GpuTexture texture;
	private static GpuTextureView view;

	private Preview() {}

	static void upload(int[] argb, int w, int h) {
		if (texture == null || texture.getWidth(0) != w || texture.getHeight(0) != h) {
			if (texture != null) {
				view.close();
				texture.close();
			}
			texture = RenderSystem.getDevice().createTexture("Epic Rewind preview", GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING, GpuFormat.RGBA8_UNORM, w, h, 1, 1);
			view = RenderSystem.getDevice().createTextureView(texture);
		}
		ByteBuffer b = MemoryUtil.memAlloc(w * h * 4);
		try {
			// 0xAARRGGBB to red, green, blue, alpha in memory
			for (int i = 0; i < w * h; i++) b.putInt(i * 4, argb[i] & 0xFF00FF00 | argb[i] >>> 16 & 0xFF | (argb[i] & 0xFF) << 16);
			RenderSystem.getDevice().createCommandEncoder().writeToTexture(texture, b, 0, 0, 0, 0, w, h);
		} finally {
			MemoryUtil.memFree(b);
		}
	}

	static void draw(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		if (texture != null) g.blit(view, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR), x, y, x + w, y + h, 0f, 1f, 0f, 1f);
	}
}
