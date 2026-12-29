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

	// 손 다음에 항상 실행되는 화면 효과(불 등) 직전. 손 전용 투영이 설정된 상태.
	// Iris가 손 그리기 호출을 건너뛰어도 이 지점은 지나감
	@Inject(method = "render3dHud", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/ScreenEffectRenderer;submit(FLnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/PlayerRenderState;Lnet/minecraft/client/renderer/state/level/CameraRenderState;Z)V"))
	private void entityMosaic$hand(CameraRenderState camera, PlayerRenderState player, OptionsRenderState options, boolean flag, CallbackInfo ci) {
		MosaicRenderer.renderHand((GameRenderer) (Object) this, camera, player);
	}
}
