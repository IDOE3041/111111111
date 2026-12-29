package com.idoe.mosaic;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Optional;
import java.util.OptionalDouble;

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
import com.mojang.renderpearl.api.textures.GpuTextureView;
import org.joml.Matrix4fStack;
import org.joml.Vector4f;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollection;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.chunk.ChunkSectionLayerGroup;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.Identifier;

/** 대상만 별도 화면에 한 번 더 그려 모양을 얻고, 그 모양대로 모자이크합니다. */
public final class MosaicRenderer {
	private static RenderPipeline worldPipeline;
	private static RenderPipeline handPipeline;
	private static GpuBuffer uniforms;
	private static TextureTarget scene;
	private static TextureTarget mask;

	private static final SubmitNodeStorage maskSubmits = new SubmitNodeStorage();
	private static boolean submitted;
	private static ChunkSectionsToRender terrain;

	static void init() {
		worldPipeline = pipeline("pipeline/mosaic", false);
		handPipeline = pipeline("pipeline/mosaic_hand", true);
	}

	private static RenderPipeline pipeline(String name, boolean hand) {
		BindGroupLayout.Builder layout = BindGroupLayout.builder()
				.withUniform("SceneSampler", UniformType.COMBINED_IMAGE_SAMPLER)
				.withUniform("DepthSampler", UniformType.COMBINED_IMAGE_SAMPLER)
				.withUniform("MosaicConfig", UniformType.UNIFORM_BUFFER);

		if (!hand) {
			layout.withUniform("MaskSampler", UniformType.COMBINED_IMAGE_SAMPLER);
		}

		RenderPipeline.Builder builder = RenderPipeline.builder()
				.withLocation(Identifier.fromNamespaceAndPath(MosaicMod.ID, name))
				.withVertexShader("core/screenquad")
				.withFragmentShader(Identifier.fromNamespaceAndPath(MosaicMod.ID, "core/mosaic"))
				.withBindGroupLayout(layout.build())
				.withColorTargetState(ColorTargetState.DEFAULT)
				.withPrimitiveTopology(PrimitiveTopology.TRIANGLES);

		if (hand) {
			builder.withShaderDefine("HAND");
		}

		return RenderPipelines.register(builder.build());
	}

	public static void setTerrain(ChunkSectionsToRender sections) {
		terrain = sections;
	}

	/** 게임이 대상 목록을 비우기 전에, 같은 대상을 마스크용으로 한 번 더 등록합니다. */
	public static void submit(LevelRenderer levelRenderer, LevelRenderState state) {
		if (!Config.enabled) {
			return;
		}

		LevelRendererAccessor accessor = (LevelRendererAccessor) levelRenderer;
		PoseStack poseStack = new PoseStack();

		if (Config.entities && !state.entityRenderStates.isEmpty()) {
			accessor.entityMosaic$submitEntities(poseStack, state, maskSubmits);
			submitted = true;
		}

		if (Config.blockEntities && !state.blockEntityRenderStates.isEmpty()) {
			accessor.entityMosaic$submitBlockEntities(poseStack, state, maskSubmits);
			submitted = true;
		}

		if (Config.particles && !state.particlesRenderState.particles.isEmpty()) {
			state.particlesRenderState.submit(maskSubmits, state.cameraRenderState);
			submitted = true;
		}
	}

	/** 월드를 그린 직후(손과 HUD를 그리기 전)에 호출됩니다. */
	public static void renderWorld() {
		if (!submitted) {
			return;
		}

		submitted = false;
		Minecraft mc = Minecraft.getInstance();
		RenderTarget main = mc.gameRenderer.mainRenderTarget();
		resize(main);

		// 그림자, 이름표, 외곽선은 모자이크 대상에서 제외
		for (SubmitNodeCollection collection : maskSubmits.getSubmitsPerOrder().values()) {
			collection.shadows.clear();
			collection.nameTags.clear();
			collection.shapeOutlines.clear();
			collection.outline.clear();
		}

		Matrix4fStack modelView = RenderSystem.getModelViewStack();
		modelView.pushMatrix();
		modelView.mul(mc.gameRenderer.gameRenderState().levelRenderState.cameraRenderState.viewRotationMatrix);

		try (FeatureRenderDispatcher.PreparedFrame frame = mc.gameRenderer.featureRenderDispatcher().prepareFrame(maskSubmits)) {
			CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();

			// 1) 불투명한 블록을 먼저 그려 벽에 가려지는 부분을 걸러냄 (물, 유리는 가리지 않음)
			try (RenderPass pass = encoder.createRenderPass(() -> "entity_mosaic terrain",
					mask.getColorTextureView(), Optional.of(new Vector4f()),
					mask.getDepthTextureView(), OptionalDouble.of(RenderSystem.DEFAULT_DEPTH_CLEAR_VALUE))) {
				RenderSystem.bindDefaultUniforms(pass);

				if (terrain != null) {
					terrain.renderGroup(ChunkSectionLayerGroup.OPAQUE, pass,
							((LevelRendererAccessor) mc.levelRenderer).entityMosaic$sampler(),
							mc.getTextureManager().getTexture(TextureAtlas.LOCATION_BLOCKS).getTextureView(), false);
				}
			}

			// 2) 색만 지우고 대상을 그림
			encoder.clearColorTexture(mask.getColorTexture(), new Vector4f());

			try (RenderPass pass = encoder.createRenderPass(() -> "entity_mosaic mask",
					mask.getColorTextureView(), Optional.empty(),
					mask.getDepthTextureView(), OptionalDouble.empty())) {
				RenderSystem.bindDefaultUniforms(pass);
				FeatureRenderDispatcher.renderAllFeatures(pass, frame);
			}
		} finally {
			modelView.popMatrix();
			terrain = null;
		}

		composite(main, worldPipeline, mask.getDepthTextureView(), mask.getColorTextureView());
	}

	/** 손을 그린 직후에 호출됩니다. */
	public static void renderHand(RenderTarget handTarget) {
		if (!Config.enabled || !Config.hand) {
			return;
		}

		RenderTarget main = Minecraft.getInstance().gameRenderer.mainRenderTarget();
		resize(main);
		composite(main, handPipeline, handTarget.getDepthTextureView(), null);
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

	private static void composite(RenderTarget main, RenderPipeline pipeline, GpuTextureView depth, GpuTextureView maskColor) {
		if (uniforms == null) {
			uniforms = RenderSystem.getDevice().createBuffer(() -> "entity_mosaic uniforms",
					GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, 32);
		}

		ByteBuffer data = ByteBuffer.allocateDirect(32).order(ByteOrder.nativeOrder());
		data.putFloat(main.width).putFloat(main.height).putFloat(Config.size)
				.putFloat((float) RenderSystem.DEFAULT_DEPTH_CLEAR_VALUE);
		data.putFloat(Float.parseFloat(System.getProperty("mosaicDebug", "0"))).putFloat(0).putFloat(0).putFloat(0);
		data.flip();

		scene.copyColorFrom(main);
		CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
		encoder.writeToBuffer(uniforms.slice(), data);
		GpuSampler sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);

		try (RenderPass pass = encoder.createRenderPass(() -> "entity_mosaic", main.getColorTextureView(), Optional.empty())) {
			pass.setPipeline(RenderSystem.getCompiledPipeline(pipeline));
			pass.setUniform("SceneSampler", scene.getColorTextureView(), sampler);
			pass.setUniform("DepthSampler", depth, sampler);

			if (maskColor != null) {
				pass.setUniform("MaskSampler", maskColor, sampler);
			}

			pass.setUniform("MosaicConfig", uniforms);
			pass.draw(3, 1, 0, 0);
		}
	}
}
