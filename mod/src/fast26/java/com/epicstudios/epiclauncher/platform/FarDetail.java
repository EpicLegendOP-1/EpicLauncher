package com.epicstudios.epiclauncher.platform;

import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.client.rewind.Exporter;
import com.epicstudios.epiclauncher.client.rewind.Rewind;
import com.epicstudios.epiclauncher.client.rewind.ShaderPacks;
import com.mojang.blaze3d.ProjectionType;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.feature.ItemFeatureRenderer;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import org.joml.Matrix4f;
import org.joml.Vector3fc;

/**
 * FPS Boost: a sword or a totem is a flat picture with an edge around every pixel, so it has 30 to 60 faces, and most
 * of the processor time in a fight goes into the items and armor of the players around. This leaves out the faces that
 * can't be seen, and further away also the edges, which are about one pixel wide there.
 */
public final class FarDetail {
	/** What the picture is stretched by at a field of view of 70. */
	private static final float NORMAL_VIEW = 1.428f;
	private static final float EDGE = 1 / 16f + 0.001f;
	private static final List<BakedQuad> FACES = new ArrayList<>();
	private static final Matrix4f TO_ITEM = new Matrix4f();
	private static final float[] FROM = new float[3], TO = new float[3];

	private FarDetail() {}

	/** True when something drawn in the world with this pose is too far away to see small details. Zooming in brings it closer. */
	public static boolean far(Matrix4f pose) {
		// the player in the inventory and items in slots are drawn without perspective
		if (!Modules.BOOST.enabled() || RenderSystem.getProjectionType() != ProjectionType.PERSPECTIVE) return false;
		float d = pose.m30() * pose.m30() + pose.m31() * pose.m31() + pose.m32() * pose.m32();
		double max = Modules.BOOST.detail.get();
		if (d <= max * max) return false;
		float zoom = Math.abs(Minecraft.getInstance().gameRenderer.gameRenderState().levelRenderState.cameraRenderState.projectionMatrix.m11()) / NORMAL_VIEW;
		return d > max * max * Math.max(1, zoom * zoom) && !Rewind.playing() && Exporter.running() == null;
	}

	/**
	 * The faces of an item that can be seen. Minecraft works out all of them, and the graphics card then throws away the
	 * half that faces away. Leaving that half out changes nothing in the picture. The list is only good until the next call.
	 */
	public static List<BakedQuad> faces(ItemFeatureRenderer.Submit submit, List<BakedQuad> quads) {
		if (quads.size() < 2 || !Modules.BOOST.enabled() || submit.displayContext().firstPerson()
			|| RenderSystem.getProjectionType() != ProjectionType.PERSPECTIVE) return quads;
		Matrix4f pose = submit.pose().pose();
		boolean flat = far(pose);
		// a mirrored item shows its other side, and the shadows of a shader pack are seen from the sun
		boolean cull = pose.determinantAffine() > 0 && !ShaderPacks.inUse();
		if (!flat && !cull) return quads;
		if (cull) {
			Matrix4f in = pose.invertAffine(TO_ITEM);
			look(Direction.Axis.X, in.m30(), in.m00(), in.m10(), in.m20());
			look(Direction.Axis.Y, in.m31(), in.m01(), in.m11(), in.m21());
			look(Direction.Axis.Z, in.m32(), in.m02(), in.m12(), in.m22());
		}
		FACES.clear();
		for (int i = 0, n = quads.size(); i < n; i++) {
			BakedQuad q = quads.get(i);
			if (cull && hidden(q) || flat && q.direction().getAxis() != Direction.Axis.Z && edge(q)) continue;
			FACES.add(q);
		}
		return FACES;
	}

	/** Where the camera is along one side of the item, less what View Bobbing can move it. */
	private static void look(Direction.Axis axis, float eye, float x, float y, float z) {
		float bob = 0.2f * (float) Math.sqrt(x * x + y * y + z * z);
		FROM[axis.ordinal()] = eye + bob;
		TO[axis.ordinal()] = eye - bob;
	}

	/** True when the camera is behind this face. Faces that are turned are always drawn. */
	private static boolean hidden(BakedQuad q) {
		Direction d = q.direction();
		int a = d.getAxis().ordinal();
		float at = q.position0().get(a);
		if (q.position1().get(a) != at || q.position2().get(a) != at || q.position3().get(a) != at) return false;
		return d.getAxisDirection() == Direction.AxisDirection.POSITIVE ? FROM[a] < at : TO[a] > at;
	}

	/** Item pictures lie in the middle of their block, one pixel thick. */
	private static boolean edge(BakedQuad q) {
		return middle(q.position0()) && middle(q.position1()) && middle(q.position2()) && middle(q.position3());
	}

	private static boolean middle(Vector3fc p) {
		return Math.abs(p.z() - 0.5f) < EDGE / 2;
	}
}
