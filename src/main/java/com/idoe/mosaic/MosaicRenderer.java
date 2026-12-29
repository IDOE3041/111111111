package com.idoe.mosaic;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.mojang.renderpearl.api.textures.FilterMode;
import org.joml.Matrix4f;
import org.joml.Vector4f;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** 대상의 상자를 화면에 투영해, 그 영역을 모자이크로 다시 그립니다. */
public final class MosaicRenderer {
	private static final int MAX_RECTS = 128;
	private static final float NEAR_W = 0.05f;

	private static RenderPipeline pipeline;
	private static GpuBuffer uniforms;
	private static TextureTarget copy;

	private static final List<AABB> boxes = new ArrayList<>();
	private static final Matrix4f projection = new Matrix4f();

	static void init() {
		pipeline = RenderPipelines.register(RenderPipeline.builder()
				.withLocation(Identifier.fromNamespaceAndPath(MosaicMod.ID, "pipeline/mosaic"))
				.withVertexShader("core/screenquad")
				.withFragmentShader(Identifier.fromNamespaceAndPath(MosaicMod.ID, "core/mosaic"))
				.withBindGroupLayout(BindGroupLayout.builder()
						.withUniform("InSampler", UniformType.COMBINED_IMAGE_SAMPLER)
						.withUniform("MosaicConfig", UniformType.UNIFORM_BUFFER)
						.build())
				.withColorTargetState(ColorTargetState.DEFAULT)
				.withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
				.build());
	}

	/** 월드를 그리기 전에, 이번 프레임에 보이는 대상의 상자를 모읍니다. */
	public static void collect() {
		boxes.clear();
		Minecraft mc = Minecraft.getInstance();

		if (!Config.enabled || mc.level == null || mc.getCameraEntity() == null) {
			return;
		}

		LevelRenderState state = mc.gameRenderer.gameRenderState().levelRenderState;
		Vec3 camera = state.cameraRenderState.pos;
		List<AABB> found = new ArrayList<>();

		if (Config.entities) {
			for (EntityRenderState e : state.entityRenderStates) {
				if (e.isInvisible || e.boundingBoxWidth <= 0 || e.boundingBoxHeight <= 0) {
					continue;
				}

				double half = e.boundingBoxWidth / 2.0;
				AABB box = new AABB(e.x - half, e.y, e.z - half, e.x + half, e.y + e.boundingBoxHeight, e.z + half);

				if (visible(mc, camera, box, null)) {
					// 팔다리처럼 상자 밖으로 나오는 부분을 위한 여유
					found.add(box.inflate(0.1));
				}
			}
		}

		if (Config.blockEntities) {
			for (BlockEntityRenderState b : state.blockEntityRenderStates) {
				AABB box = new AABB(b.blockPos);

				if (visible(mc, camera, box, b.blockPos)) {
					found.add(box);
				}
			}
		}

		found.sort(Comparator.comparingDouble(b -> b.getCenter().distanceToSqr(camera)));
		boxes.addAll(found.subList(0, Math.min(found.size(), MAX_RECTS)));
	}

	/** 벽에 완전히 가려진 대상은 제외합니다. */
	private static boolean visible(Minecraft mc, Vec3 camera, AABB box, BlockPos self) {
		Vec3 c = box.getCenter();
		double x = box.getXsize() * 0.45;
		double y = box.getYsize() * 0.45;
		double z = box.getZsize() * 0.45;

		for (int i = 0; i < 9; i++) {
			Vec3 to = i == 8 ? c : c.add((i & 1) == 0 ? -x : x, (i & 2) == 0 ? -y : y, (i & 4) == 0 ? -z : z);
			BlockHitResult hit = mc.level.clip(new ClipContext(camera, to,
					ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, mc.getCameraEntity()));

			if (hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(self)) {
				return true;
			}
		}

		return false;
	}

	public static void setProjection(Matrix4f matrix) {
		projection.set(matrix);
	}

	/** 월드를 그린 직후(손과 HUD를 그리기 전)에 호출됩니다. */
	public static void render() {
		if (boxes.isEmpty()) {
			return;
		}

		Minecraft mc = Minecraft.getInstance();
		RenderTarget main = mc.gameRenderer.mainRenderTarget();
		CameraRenderState camera = mc.gameRenderer.gameRenderState().levelRenderState.cameraRenderState;
		Matrix4f viewProjection = new Matrix4f(projection).mul(camera.viewRotationMatrix);

		ByteBuffer data = ByteBuffer.allocateDirect(16 + MAX_RECTS * 16).order(ByteOrder.nativeOrder());
		data.position(16);
		int count = 0;

		for (AABB box : boxes) {
			float[] r = project(box, camera.pos, viewProjection, main.width, main.height);

			if (r != null) {
				data.putFloat(r[0]).putFloat(r[1]).putFloat(r[2]).putFloat(r[3]);
				count++;
			}
		}

		if (count == 0) {
			return;
		}

		data.putFloat(0, main.width).putFloat(4, main.height).putFloat(8, Config.size).putFloat(12, count);
		data.position(0);

		if (copy == null || copy.width != main.width || copy.height != main.height) {
			if (copy != null) {
				copy.destroyBuffers();
			}

			copy = new TextureTarget("entity_mosaic copy", main.width, main.height,
					main.getColorTexture().getFormat(), null);
		}

		if (uniforms == null) {
			uniforms = RenderSystem.getDevice().createBuffer(() -> "entity_mosaic uniforms",
					GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, data.capacity());
		}

		copy.copyColorFrom(main);
		CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
		encoder.writeToBuffer(uniforms.slice(), data);

		try (RenderPass pass = encoder.createRenderPass(() -> "entity_mosaic", main.getColorTextureView(), Optional.empty())) {
			pass.setPipeline(RenderSystem.getCompiledPipeline(pipeline));
			pass.setUniform("InSampler", copy.getColorTextureView(),
					RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
			pass.setUniform("MosaicConfig", uniforms);
			pass.draw(3, 1, 0, 0);
		}
	}

	/** 상자를 화면 픽셀 사각형으로 바꿉니다. 카메라 뒤쪽 부분은 잘라냅니다. */
	private static float[] project(AABB box, Vec3 camera, Matrix4f viewProjection, int width, int height) {
		Vector4f[] corners = new Vector4f[8];

		for (int i = 0; i < 8; i++) {
			corners[i] = viewProjection.transform(new Vector4f(
					(float) (((i & 1) == 0 ? box.minX : box.maxX) - camera.x),
					(float) (((i & 2) == 0 ? box.minY : box.maxY) - camera.y),
					(float) (((i & 4) == 0 ? box.minZ : box.maxZ) - camera.z),
					1.0f));
		}

		float[] r = {Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};

		for (int i = 0; i < 8; i++) {
			if (corners[i].w >= NEAR_W) {
				include(r, corners[i], width, height);
			}

			for (int bit = 1; bit <= 4; bit <<= 1) {
				int j = i | bit;

				if (j != i && (corners[i].w >= NEAR_W) != (corners[j].w >= NEAR_W)) {
					float t = (NEAR_W - corners[i].w) / (corners[j].w - corners[i].w);
					include(r, new Vector4f(corners[i]).lerp(corners[j], t), width, height);
				}
			}
		}

		return r[0] < width && r[2] > 0 && r[1] < height && r[3] > 0 ? r : null;
	}

	private static void include(float[] r, Vector4f clip, int width, int height) {
		float x = (clip.x / clip.w * 0.5f + 0.5f) * width;
		float y = (clip.y / clip.w * 0.5f + 0.5f) * height;
		r[0] = Math.min(r[0], x);
		r[1] = Math.min(r[1], y);
		r[2] = Math.max(r[2], x);
		r[3] = Math.max(r[3], y);
	}
}
