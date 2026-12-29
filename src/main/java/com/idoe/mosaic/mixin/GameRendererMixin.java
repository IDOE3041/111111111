package com.idoe.mosaic.mixin;

import com.idoe.mosaic.MosaicRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.OptionsRenderState;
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

	// 손을 그리는 단계 직후, 화면 효과(불 등)를 그리기 전. 손 전용 투영이 설정된 상태.
	// Iris가 손 그리기를 대신해도 이 지점은 지나감
	@Inject(method = "render3dHud", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/GameRenderer;renderItemInHand(Lnet/minecraft/client/renderer/state/level/CameraRenderState;Lnet/minecraft/client/renderer/state/level/PlayerRenderState;Lcom/mojang/renderpearl/api/textures/GpuTextureView;)V",
			shift = At.Shift.AFTER))
	private void entityMosaic$hand(CameraRenderState camera, PlayerRenderState player, OptionsRenderState options, boolean flag, CallbackInfo ci) {
		MosaicRenderer.renderHand((GameRenderer) (Object) this, camera, player);
	}
}
