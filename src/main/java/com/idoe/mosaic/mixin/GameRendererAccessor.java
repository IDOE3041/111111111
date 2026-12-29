package com.idoe.mosaic.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;

@Mixin(GameRenderer.class)
public interface GameRendererAccessor {
	@Invoker("bobHurt")
	void entityMosaic$bobHurt(CameraRenderState camera, PoseStack poseStack);

	@Invoker("bobView")
	void entityMosaic$bobView(CameraRenderState camera, PoseStack poseStack);
}
