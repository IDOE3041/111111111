package com.idoe.mosaic.mixin;

import com.idoe.mosaic.MosaicRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.renderer.GameRenderer;

@Mixin(GameRenderer.class)
public class GameRendererMixin {
	@Inject(method = "renderLevel", at = @At("HEAD"))
	private void entityMosaic$collect(CallbackInfo ci) {
		MosaicRenderer.collect();
	}

	// 화면 흔들림까지 반영된 투영 행렬
	@ModifyArg(method = "renderLevel", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/ProjectionMatrixBuffer;getBuffer(Lorg/joml/Matrix4f;)Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice;"))
	private Matrix4f entityMosaic$projection(Matrix4f matrix) {
		MosaicRenderer.setProjection(matrix);
		return matrix;
	}

	@Inject(method = "renderLevel", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/LevelRenderer;render(Lcom/mojang/blaze3d/resource/GraphicsResourceAllocator;ZLnet/minecraft/client/renderer/state/level/CameraRenderState;Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice;Lorg/joml/Vector4f;ZZ)V",
			shift = At.Shift.AFTER))
	private void entityMosaic$render(CallbackInfo ci) {
		MosaicRenderer.render();
	}
}
