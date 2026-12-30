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
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.VaultBlock;
import net.minecraft.world.level.block.TrialSpawnerBlock;
import net.minecraft.world.level.block.SpawnerBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BeaconBlock;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** 대상만 별도 화면에 한 번 더 그려 모양을 얻고, 그 모양대로 모자이크합니다. */
public final class MosaicRenderer {
	private static RenderPipeline worldPipeline;
	private static RenderPipeline occludedPipeline;
	private static GpuBuffer uniforms;
	private static TextureTarget scene;
	private static TextureTarget mask;
	/** 반투명 블록을 그리기 전의 깊이. 색유리나 물은 대상을 가린 것으로 보지 않기 위함 */
	private static TextureTarget opaque;
	private static boolean hasOpaque;

	/** 시야가 완전히 트인 대상 (물이나 유리 너머 포함) */
	private static final SubmitNodeStorage clearSubmits = new SubmitNodeStorage();
	/** 일부가 가려진 대상과 파티클. 깊이를 비교해 보이는 부분만 처리 */
	private static final SubmitNodeStorage occludedSubmits = new SubmitNodeStorage();
	private static final SubmitNodeStorage handSubmits = new SubmitNodeStorage();
	/** 이름표. 게임이 벽 너머로도 보여 주므로 가림 검사 없이 처리 */
	private static final SubmitNodeStorage nameSubmits = new SubmitNodeStorage();
	private static boolean hasNames;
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

		if (Config.nameTags) {
			submitNameTags(mc, state);
		}

		// 끈 엔티티, 블록, 손이 켠 대상 앞에 서 있을 수 있으면, 모든 대상을 깊이 비교로 처리해 덮지 않음
		boolean keepFront = !Config.entities
				|| !Config.hand // Iris는 손을 월드 처리 전에 그림
				|| state.blockEntityRenderStates.stream().anyMatch(b -> !selected(b))
				|| state.entityRenderStates.stream().anyMatch(e -> !selected(e));

		if (Config.entities) {
			split(state.entityRenderStates, e -> {
				if (!selected(e)) {
					return Visibility.HIDDEN;
				}

				return front(visibility(mc, camera, bounds(mc, e), null), keepFront);
			}, storage -> {
				// 이름표는 따로 처리하므로 몸을 등록할 때는 잠시 비움
				List<Component> names = new ArrayList<>();
				List<Component> scores = new ArrayList<>();

				for (EntityRenderState e : state.entityRenderStates) {
					names.add(e.nameTag);
					scores.add(e.scoreText);
					e.nameTag = null;
					e.scoreText = null;
				}

				try {
					accessor.entityMosaic$submitEntities(poseStack, state, storage);
				} finally {
					for (int i = 0; i < names.size(); i++) {
						state.entityRenderStates.get(i).nameTag = names.get(i);
						state.entityRenderStates.get(i).scoreText = scores.get(i);
					}
				}
			});
		}

		split(state.blockEntityRenderStates,
				b -> selected(b)
						? front(visibility(mc, camera, new AABB(b.blockPos), b.blockPos), keepFront)
						: Visibility.HIDDEN,
				storage -> accessor.entityMosaic$submitBlockEntities(poseStack, state, storage));

		if (Config.particles && !state.particlesRenderState.particles.isEmpty()) {
			state.particlesRenderState.submit(occludedSubmits, state.cameraRenderState);
			hasOccluded = true;
		}
	}

	private static boolean selected(EntityRenderState e) {
		return !Config.disabledEntities.contains(BuiltInRegistries.ENTITY_TYPE.getKey(e.entityType).toString());
	}

	/** 블록 엔티티는 상자, 표지판, 그 밖의 블록으로 나눠 켜고 끔 */
	private static boolean selected(BlockEntityRenderState b) {
		String id = BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(b.blockEntityType).getPath();

		if (id.endsWith("chest")) {
			return Config.chests;
		}

		return id.endsWith("sign") ? Config.signs : Config.otherBlocks;
	}

	private static Visibility front(Visibility visibility, boolean keepFront) {
		return keepFront && visibility == Visibility.CLEAR ? Visibility.PARTIAL : visibility;
	}

	/** 몸이 가려졌는지와 상관없이, 게임이 그리는 이름표를 따로 등록합니다. */
	@SuppressWarnings("unchecked")
	private static void submitNameTags(Minecraft mc, LevelRenderState state) {
		CameraRenderState camera = state.cameraRenderState;

		for (EntityRenderState e : state.entityRenderStates) {
			if ((e.nameTag == null && e.scoreText == null) || e.nameTagAttachment == null || !selected(e)) {
				continue;
			}

			EntityRenderer<?, EntityRenderState> renderer =
					(EntityRenderer<?, EntityRenderState>) (EntityRenderer<?, ?>) mc.getEntityRenderDispatcher().getRenderer(e);
			Vec3 pos = new Vec3(e.x, e.y, e.z).add(renderer.getRenderOffset(e));

			// 웅크린 대상의 이름표는 벽 너머로 보이지 않으므로, 가려졌으면 건너뜀
			if (e.isDiscrete && !isOpen(mc, camera.pos, pos.add(e.nameTagAttachment).add(0, 0.5, 0), null)) {
				continue;
			}

			PoseStack poseStack = new PoseStack();
			poseStack.translate(pos.x - camera.pos.x, pos.y - camera.pos.y, pos.z - camera.pos.z);

			if (e.scoreText != null) {
				nameSubmits.submitNameTag(poseStack, e.nameTagAttachment, 0, e.scoreText,
						!e.isDiscrete, e.lightCoords, camera);
				poseStack.translate(0.0F, 9.0F * 1.15F * 0.025F, 0.0F);
			}

			if (e.nameTag != null) {
				nameSubmits.submitNameTag(poseStack, e.nameTagAttachment, 0, e.nameTag,
						!e.isDiscrete, e.lightCoords, camera);
			}

			hasNames = true;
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

	/**
	 * 대상이 실제로 차지하는 상자. 그림이나 액자는 벽에 붙은 얇은 판이라,
	 * 가로세로가 같은 기둥으로 보면 벽 속까지 검사해 가려졌다고 잘못 판단합니다.
	 */
	private static AABB bounds(Minecraft mc, EntityRenderState e) {
		Vec3 pos = new Vec3(e.x, e.y, e.z);

		// 움직이지 않는 대상(그림, 액자 등)은 위치가 정확히 일치하므로 실제 상자를 사용
		for (Entity entity : mc.level.getEntities((Entity) null, new AABB(pos, pos).inflate(0.5), _ -> true)) {
			if (entity.position().distanceToSqr(pos) < 1.0E-4) {
				return entity.getBoundingBox();
			}
		}

		double half = e.boundingBoxWidth / 2.0;
		return new AABB(e.x - half, e.y, e.z - half, e.x + half, e.y + e.boundingBoxHeight, e.z + half);
	}

	/** 카메라에서 상자의 중심과 모서리까지 블록에 막히는지 확인합니다. */
	private static Visibility visibility(Minecraft mc, Vec3 camera, AABB box, BlockPos self) {
		Vec3 c = box.getCenter();
		double x = box.getXsize() * 0.45;
		double y = box.getYsize() * 0.45;
		double z = box.getZsize() * 0.45;
		int open = 0;

		for (int i = 0; i < 9; i++) {
			Vec3 to = i == 8 ? c : c.add((i & 1) == 0 ? -x : x, (i & 2) == 0 ? -y : y, (i & 4) == 0 ? -z : z);

			if (isOpen(mc, camera, to, self)) {
				open++;
			}
		}

		return open == 0 ? Visibility.HIDDEN : open == 9 ? Visibility.CLEAR : Visibility.PARTIAL;
	}

	/** 두 점 사이를 시야를 막는 블록 없이 이을 수 있는지 */
	private static boolean isOpen(Minecraft mc, Vec3 from, Vec3 to, BlockPos self) {
		CollisionContext context = CollisionContext.of(mc.getCameraEntity());
		boolean leavesHaveHoles = mc.options.cutoutLeaves().get();

		return BlockGetter.traverseBlocks(from, to, context, (ctx, pos) -> {
			BlockState block = mc.level.getBlockState(pos);

			if (pos.equals(self) || seeThrough(block, leavesHaveHoles)) {
				return null;
			}

			return block.getVisualShape(mc.level, pos, ctx).clip(from, to, pos) == null ? null : Boolean.FALSE;
		}, _ -> Boolean.TRUE);
	}

	/** 뒤가 비쳐 보이는 블록. 유리와 물은 게임의 시야 모양이 원래 비어 있어 여기에 없어도 통과합니다. */
	private static boolean seeThrough(BlockState block, boolean leavesHaveHoles) {
		Block type = block.getBlock();

		return block.getRenderShape() == RenderShape.INVISIBLE // 방벽, 빛 블록 등
				|| type instanceof BeaconBlock
				|| type instanceof SpawnerBlock
				|| type instanceof TrialSpawnerBlock
				|| type instanceof VaultBlock
				|| type instanceof FenceBlock
				|| type instanceof FenceGateBlock
				|| (leavesHaveHoles && type instanceof LeavesBlock);
	}

	public static boolean needsOpaqueDepth() {
		return hasOccluded;
	}

	/** 불투명한 것만 그려진 상태의 깊이를 저장하고, 이어서 그릴 패스를 만듭니다. */
	public static RenderPass captureOpaqueDepth() {
		RenderTarget main = Minecraft.getInstance().gameRenderer.mainRenderTarget();

		if (opaque == null || opaque.width != main.width || opaque.height != main.height) {
			if (opaque != null) {
				opaque.destroyBuffers();
			}

			opaque = new TextureTarget("entity_mosaic opaque", main.width, main.height,
					main.getColorTexture().getFormat(), main.getDepthTexture().getFormat());
		}

		opaque.copyDepthFrom(main);
		hasOpaque = true;

		RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
				() -> "entity_mosaic translucent", main.getColorTextureView(), Optional.empty(),
				main.getDepthTextureView(), OptionalDouble.empty());
		RenderSystem.bindDefaultUniforms(pass);
		return pass;
	}

	/** 월드를 그린 직후(손과 HUD를 그리기 전)에 호출됩니다. */
	public static void renderWorld() {
		Minecraft mc = Minecraft.getInstance();

		if (!hasClear && !hasOccluded && !hasNames) {
			return;
		}

		Matrix4fStack modelView = RenderSystem.getModelViewStack();
		modelView.pushMatrix();
		modelView.mul(mc.gameRenderer.gameRenderState().levelRenderState.cameraRenderState.viewRotationMatrix);

		try {
			if (hasOccluded) {
				hasOccluded = false;
				mosaic(occludedSubmits, occludedPipeline, false);
			}

			if (hasClear) {
				hasClear = false;
				mosaic(clearSubmits, worldPipeline, false);
			}

			if (hasNames) {
				hasNames = false;
				mosaic(nameSubmits, worldPipeline, true);
			}
		} finally {
			modelView.popMatrix();
			hasOpaque = false;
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
			mosaic(handSubmits, worldPipeline, false);
		} finally {
			modelView.popMatrix();
		}
	}

	/** 대상을 마스크에 그린 뒤 그 모양대로 화면을 모자이크합니다. */
	private static void mosaic(SubmitNodeStorage submits, RenderPipeline pipeline, boolean keepNames) {
		Minecraft mc = Minecraft.getInstance();
		RenderTarget main = mc.gameRenderer.mainRenderTarget();
		resize(main);

		// 그림자, 외곽선, (이름표 전용이 아니면) 이름표는 모자이크 대상에서 제외
		for (SubmitNodeCollection collection : submits.getSubmitsPerOrder().values()) {
			collection.shadows.clear();

			if (!keepNames) {
				collection.nameTags.clear();
			}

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

		// 가림 검사는 반투명 블록이 빠진 깊이를 사용
		boolean useOpaque = hasOpaque && pipeline == occludedPipeline
				&& opaque.width == main.width && opaque.height == main.height;
		composite(main, pipeline, useOpaque ? opaque : main);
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

	private static void composite(RenderTarget main, RenderPipeline pipeline, RenderTarget depth) {
		if (uniforms == null) {
			uniforms = RenderSystem.getDevice().createBuffer(() -> "entity_mosaic uniforms",
					GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, 32);
		}

		ByteBuffer data = ByteBuffer.allocateDirect(32).order(ByteOrder.nativeOrder());
		data.putFloat(main.width).putFloat(main.height).putFloat(Config.size)
				.putFloat((float) RenderSystem.DEFAULT_DEPTH_CLEAR_VALUE)
				.putFloat(Config.black ? 1 : 0).putFloat(0).putFloat(0).putFloat(0);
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
			pass.setUniform("MainDepthSampler", depth.getDepthTextureView(), sampler);

			pass.setUniform("MosaicConfig", uniforms);
			pass.draw(3, 1, 0, 0);
		}
	}
}
