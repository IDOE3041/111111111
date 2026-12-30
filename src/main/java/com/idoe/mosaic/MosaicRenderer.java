package com.idoe.mosaic;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.function.Consumer;
import java.util.function.Function;

import com.idoe.mosaic.mixin.GameRendererAccessor;
import com.idoe.mosaic.mixin.LevelRendererAccessor;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.joml.Vector4f;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollection;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** 대상만 별도 화면에 한 번 더 그려 모양을 얻고, 그 모양대로 모자이크합니다. */
public final class MosaicRenderer {
	private static RenderPipeline worldPipeline;
	private static RenderPipeline occludedPipeline;
	private static GpuBuffer uniforms;
	private static TextureTarget scene;
	private static TextureTarget mask;

	/** 시야가 완전히 트인 대상 (물이나 유리 너머 포함) */
	private static final SubmitNodeStorage clearSubmits = new SubmitNodeStorage();
	/** 일부가 가려진 대상과 파티클. 깊이를 비교해 보이는 부분만 처리 */
	private static final SubmitNodeStorage occludedSubmits = new SubmitNodeStorage();
	private static final SubmitNodeStorage handSubmits = new SubmitNodeStorage();
	private static boolean hasClear;
	private static boolean hasOccluded;

	private enum Visibility { HIDDEN, PARTIAL, CLEAR }

	static void init() {
		worldPipeline = pipeline("pipeline/mosaic", false);
		occludedPipeline = pipeline("pipeline/mosaic_occluded", true);
	}

	private static RenderPipeline pipeline(String name, boolean occlude) {
		RenderPipeline.Builder builder = RenderPipeline.builder()
				.withLocation(Identifier.fromNamespaceAndPath(MosaicMod.ID, name))
				.withVertexShader("core/screenquad")
				.withFragmentShader(Identifier.fromNamespaceAndPath(MosaicMod.ID, "core/mosaic"))
				.withBindGroupLayout(BindGroupLayout.builder()
						.withUniform("SceneSampler", UniformType.COMBINED_IMAGE_SAMPLER)
						.withUniform("MaskSampler", UniformType.COMBINED_IMAGE_SAMPLER)
						.withUniform("DepthSampler", UniformType.COMBINED_IMAGE_SAMPLER)
						.withUniform("MainDepthSampler", UniformType.COMBINED_IMAGE_SAMPLER)
						.withUniform("MosaicConfig", UniformType.UNIFORM_BUFFER)
						.build())
				.withColorTargetState(ColorTargetState.DEFAULT)
				.withPrimitiveTopology(PrimitiveTopology.TRIANGLES);

		if (occlude) {
			builder.withShaderDefine("OCCLUDE");
		}

		return RenderPipelines.register(builder.build());
	}

	/** 게임이 대상 목록을 비우기 전에, 같은 대상을 마스크용으로 한 번 더 등록합니다. */
	public static void submit(LevelRenderer levelRenderer, LevelRenderState state) {
		Minecraft mc = Minecraft.getInstance();

		if (!Config.enabled || mc.level == null || mc.getCameraEntity() == null) {
			return;
		}

		LevelRendererAccessor accessor = (LevelRendererAccessor) levelRenderer;
		Vec3 camera = state.cameraRenderState.pos;
		PoseStack poseStack = new PoseStack();

		if (Config.entities) {
			split(state.entityRenderStates, e -> {
				double half = e.boundingBoxWidth / 2.0;
				return visibility(mc, camera, new AABB(e.x - half, e.y, e.z - half,
						e.x + half, e.y + e.boundingBoxHeight, e.z + half), null);
			}, storage -> {
				// 이름표는 모자이크하지 않도록 잠시 비움
				List<Component> names = new ArrayList<>();

				for (EntityRenderState e : state.entityRenderStates) {
					names.add(e.nameTag);
					e.nameTag = null;
				}

				try {
					accessor.entityMosaic$submitEntities(poseStack, state, storage);
				} finally {
					for (int i = 0; i < names.size(); i++) {
						state.entityRenderStates.get(i).nameTag = names.get(i);
					}
				}
			});
		}

		if (Config.blockEntities) {
			split(state.blockEntityRenderStates, b -> visibility(mc, camera, new AABB(b.blockPos), b.blockPos),
					storage -> accessor.entityMosaic$submitBlockEntities(poseStack, state, storage));
		}

		if (Config.particles && !state.particlesRenderState.particles.isEmpty()) {
			state.particlesRenderState.submit(occludedSubmits, state.cameraRenderState);
			hasOccluded = true;
		}
	}

	/** 목록을 잠시 가시성별로 걸러서 등록한 뒤 원래대로 되돌립니다. 완전히 가려진 대상은 빠집니다. */
	private static <T> void split(List<T> states, Function<T, Visibility> classify, Consumer<SubmitNodeStorage> submit) {
		if (states.isEmpty()) {
			return;
		}

		List<T> original = new ArrayList<>(states);
		List<T> clear = new ArrayList<>();
		List<T> partial = new ArrayList<>();

		for (T state : original) {
			switch (classify.apply(state)) {
				case CLEAR -> clear.add(state);
				case PARTIAL -> partial.add(state);
				case HIDDEN -> { }
			}
		}

		try {
			if (!clear.isEmpty()) {
				states.clear();
				states.addAll(clear);
				submit.accept(clearSubmits);
				hasClear = true;
			}

			if (!partial.isEmpty()) {
				states.clear();
				states.addAll(partial);
				submit.accept(occludedSubmits);
				hasOccluded = true;
			}
		} finally {
			states.clear();
			states.addAll(original);
		}
	}

	/** 카메라에서 상자의 중심과 모서리까지 블록에 막히는지 확인합니다. 유리와 물은 막지 않습니다. */
	private static Visibility visibility(Minecraft mc, Vec3 camera, AABB box, BlockPos self) {
		Vec3 c = box.getCenter();
		double x = box.getXsize() * 0.45;
		double y = box.getYsize() * 0.45;
		double z = box.getZsize() * 0.45;
		int open = 0;

		for (int i = 0; i < 9; i++) {
			Vec3 to = i == 8 ? c : c.add((i & 1) == 0 ? -x : x, (i & 2) == 0 ? -y : y, (i & 4) == 0 ? -z : z);
			BlockHitResult hit = mc.level.clip(new ClipContext(camera, to,
					ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, mc.getCameraEntity()));

			if (hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(self)) {
				open++;
			}
		}

		return open == 0 ? Visibility.HIDDEN : open == 9 ? Visibility.CLEAR : Visibility.PARTIAL;
	}

	/** 월드를 그린 직후(손과 HUD를 그리기 전)에 호출됩니다. */
	public static void renderWorld() {
		Minecraft mc = Minecraft.getInstance();

		if (!hasClear && !hasOccluded) {
			return;
		}

		Matrix4fStack modelView = RenderSystem.getModelViewStack();
		modelView.pushMatrix();
		modelView.mul(mc.gameRenderer.gameRenderState().levelRenderState.cameraRenderState.viewRotationMatrix);

		try {
			if (hasOccluded) {
				hasOccluded = false;
				mosaic(occludedSubmits, occludedPipeline);
			}

			if (hasClear) {
				hasClear = false;
				mosaic(clearSubmits, worldPipeline);
			}
		} finally {
			modelView.popMatrix();
		}
	}

	/** 손과 든 아이템. 게임과 같은 변환으로 마스크에 그립니다. 항상 맨 앞이므로 가림 검사는 없습니다. */
	public static void renderHand(GameRenderer gameRenderer, CameraRenderState camera, PlayerRenderState player) {
		Minecraft mc = Minecraft.getInstance();

		if (!Config.enabled || !Config.hand || camera.isPanoramicMode || !player.hasPlayer
				|| player.firstPersonHandsAndItems == null
				|| !gameRenderer.gameRenderState().optionsRenderState.cameraType.isFirstPerson()
				|| camera.entityRenderState.isSleeping
				|| gameRenderer.gameRenderState().guiRenderState.isHudHidden
				|| mc.gameMode == null || mc.gameMode.getPlayerMode() == GameType.SPECTATOR) {
			return;
		}

		GameRendererAccessor accessor = (GameRendererAccessor) gameRenderer;
		PoseStack poseStack = new PoseStack();
		poseStack.mulPose(camera.viewRotationMatrix.invert(new Matrix4f()));

		Matrix4fStack modelView = RenderSystem.getModelViewStack();
		modelView.pushMatrix();
		modelView.mul(camera.viewRotationMatrix);

		try {
			accessor.entityMosaic$bobHurt(camera, poseStack);

			if (gameRenderer.gameRenderState().optionsRenderState.bobView) {
				accessor.entityMosaic$bobView(camera, poseStack);
			}

			IrisHand.submit(() -> gameRenderer.firstPersonHandsAndItemsRenderer.submitHandsWithItems(
					camera.cameraEntityPartialTicks, poseStack, handSubmits, player, player.firstPersonHandsAndItems));
			mosaic(handSubmits, worldPipeline);
		} finally {
			modelView.popMatrix();
		}
	}

	/** 대상을 마스크에 그린 뒤 그 모양대로 화면을 모자이크합니다. */
	private static void mosaic(SubmitNodeStorage submits, RenderPipeline pipeline) {
		Minecraft mc = Minecraft.getInstance();
		RenderTarget main = mc.gameRenderer.mainRenderTarget();
		resize(main);

		// 그림자, 이름표, 외곽선은 모자이크 대상에서 제외
		for (SubmitNodeCollection collection : submits.getSubmitsPerOrder().values()) {
			collection.shadows.clear();
			collection.nameTags.clear();
			collection.shapeOutlines.clear();
			collection.outline.clear();
		}

		try (FeatureRenderDispatcher.PreparedFrame frame = mc.gameRenderer.featureRenderDispatcher().prepareFrame(submits)) {
			CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();

			try (RenderPass pass = encoder.createRenderPass(() -> "entity_mosaic mask",
					mask.getColorTextureView(), Optional.of(new Vector4f(0, 0, 0, 0)),
					mask.getDepthTextureView(), OptionalDouble.of(RenderSystem.DEFAULT_DEPTH_CLEAR_VALUE))) {
				RenderSystem.bindDefaultUniforms(pass);
				FeatureRenderDispatcher.renderAllFeatures(pass, frame);
			}
		}

		composite(main, pipeline);
	}

	private static void resize(RenderTarget main) {
		if (scene != null && scene.width == main.width && scene.height == main.height) {
			return;
		}

		if (scene != null) {
			scene.destroyBuffers();
			mask.destroyBuffers();
		}

		scene = new TextureTarget("entity_mosaic scene", main.width, main.height,
				main.getColorTexture().getFormat(), null);
		mask = new TextureTarget("entity_mosaic mask", main.width, main.height,
				main.getColorTexture().getFormat(), main.getDepthTexture().getFormat());
	}

	private static void composite(RenderTarget main, RenderPipeline pipeline) {
		if (uniforms == null) {
			uniforms = RenderSystem.getDevice().createBuffer(() -> "entity_mosaic uniforms",
					GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, 16);
		}

		ByteBuffer data = ByteBuffer.allocateDirect(16).order(ByteOrder.nativeOrder());
		data.putFloat(main.width).putFloat(main.height).putFloat(Config.size)
				.putFloat((float) RenderSystem.DEFAULT_DEPTH_CLEAR_VALUE);
		data.flip();

		scene.copyColorFrom(main);
		CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
		encoder.writeToBuffer(uniforms.slice(), data);
		GpuSampler sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);

		try (RenderPass pass = encoder.createRenderPass(() -> "entity_mosaic", main.getColorTextureView(), Optional.empty())) {
			pass.setPipeline(RenderSystem.getCompiledPipeline(pipeline));
			pass.setUniform("SceneSampler", scene.getColorTextureView(), sampler);
			pass.setUniform("MaskSampler", mask.getColorTextureView(), sampler);
			pass.setUniform("DepthSampler", mask.getDepthTextureView(), sampler);
			pass.setUniform("MainDepthSampler", main.getDepthTextureView(), sampler);

			pass.setUniform("MosaicConfig", uniforms);
			pass.draw(3, 1, 0, 0);
		}
	}
}
