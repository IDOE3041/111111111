package com.idoe.mosaic.mixin;

import com.idoe.mosaic.MosaicRenderer;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;

@Mixin(GameRenderer.class)
public class GameRendererMixin {
	@Inject(method = "renderLevel", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/LevelRenderer;render(Lcom/mojang/blaze3d/resource/GraphicsResourceAllocator;ZLnet/minecraft/client/renderer/state/level/CameraRenderState;Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice;Lorg/joml/Vector4f;ZZ)V",
			shift = At.Shift.AFTER))
	private void entityMosaic$world(CallbackInfo ci) {
		MosaicRenderer.renderWorld();
	}

	// 손을 그린 직후, 화면 효과(불 등)를 그리기 전. handDepth에는 손과 든 아이템만 기록됨
	@Inject(method = "renderItemInHand", at = @At("TAIL"))
	private void entityMosaic$hand(CameraRenderState camera, PlayerRenderState player, GpuTextureView handDepth, CallbackInfo ci) {
		MosaicRenderer.renderHand(handDepth);
	}
}
