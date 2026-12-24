package com.epicstudios.epiclauncher.platform;

import com.mojang.blaze3d.buffers.Std140Builder;
import java.nio.ByteBuffer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.lwjgl.system.MemoryStack;

/**
 * What the Epic Flow method knows about the camera. Each frame looks through slightly different spots of the pixels, and
 * the earlier frames, moved to where the camera looks now, fill in what one small picture can't show.
 */
final class Flow {
	/** The size of the uniform block in upscale_flow.fsh. */
	static final int SIZE = 64 + 16 + 16;
	/** Further than this in one frame is a teleport. */
	private static final double JUMP = 16;

	private final Matrix4f seen = new Matrix4f(), before = new Matrix4f();
	private Vec3 pos = Vec3.ZERO, oldPos = Vec3.ZERO;
	private boolean known;
	private int turn;
	private float x, y;

	/** Forgets the earlier frames. */
	void forget() {
		known = false;
	}

	/** The projection for this frame, moved by a part of a pixel. */
	Matrix4f project(Matrix4f projection, CameraRenderState camera, int width, int height, int fullHeight) {
		double ratio = (double) fullHeight / height;
		int turns = (int) Math.max(8, Math.min(64, Math.ceil(8 * ratio * ratio)));
		turn = turn % turns + 1;
		x = (halton(turn, 2) - 0.5f) / width;
		y = (halton(turn, 3) - 0.5f) / height;
		before.set(seen);
		oldPos = pos;
		seen.set(projection).mul(camera.viewRotationMatrix);
		pos = camera.pos;
		if (pos.distanceToSqr(oldPos) > JUMP * JUMP) known = false;
		return new Matrix4f().translation(x * 2, y * 2, 0).mul(projection);
	}

	/** The uniform block. The next frame may build on this one. */
	ByteBuffer block(MemoryStack stack, float keep, boolean zeroToOne) {
		Matrix4f back = new Matrix4f(before)
			.translate((float) (pos.x - oldPos.x), (float) (pos.y - oldPos.y), (float) (pos.z - oldPos.z))
			.mul(new Matrix4f(seen).invert());
		ByteBuffer b = Std140Builder.onStack(stack, SIZE).putMat4f(back).putVec4(x, y, keep, known ? 1 : 0)
			.putVec4(zeroToOne ? 1 : 2, zeroToOne ? 0 : -1, 0, 0).get();
		known = true;
		return b;
	}

	/** Spreads the spots evenly, whatever their number. */
	private static float halton(int i, int base) {
		float f = 1, r = 0;
		for (; i > 0; i /= base) r += (f /= base) * (i % base);
		return r;
	}
}
