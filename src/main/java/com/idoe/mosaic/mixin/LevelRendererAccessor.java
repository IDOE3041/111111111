package com.idoe.mosaic.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.textures.GpuSampler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.LevelRenderState;

@Mixin(LevelRenderer.class)
public interface LevelRendererAccessor {
	@Invoker("submitEntities")
	void entityMosaic$submitEntities(PoseStack poseStack, LevelRenderState state, SubmitNodeCollector collector);

	@Invoker("submitBlockEntities")
	void entityMosaic$submitBlockEntities(PoseStack poseStack, LevelRenderState state, SubmitNodeCollector collector);

	@Accessor("chunkLayerSampler")
	GpuSampler entityMosaic$sampler();
}
