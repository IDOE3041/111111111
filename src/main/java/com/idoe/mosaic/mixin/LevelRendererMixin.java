package com.idoe.mosaic.mixin;

import com.mojang.renderpearl.api.commands.RenderPass;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.Unique;
import com.idoe.mosaic.MosaicRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.LevelRenderState;

@Mixin(LevelRenderer.class)
public class LevelRendererMixin {
	@Inject(method = "submitFeatures", at = @At("HEAD"))
	private void entityMosaic$submit(LevelRenderState state, SubmitNodeCollector collector, boolean flag, CallbackInfo ci) {
		MosaicRenderer.submit((LevelRenderer) (Object) this, state);
	}

	// 색유리, 물 같은 반투명 블록을 그리기 직전. 깊이를 복사하려면 그리기 패스를 잠시 닫아야 해서
	// 새 패스로 바꿔 넘긴 뒤 끝날 때 닫습니다. (이미 닫힌 패스를 다시 닫는 것은 문제없음)
	@Unique
	private RenderPass entityMosaic$pass;

	@ModifyVariable(method = "executeClassicTransparency", at = @At("HEAD"), argsOnly = true)
	private RenderPass entityMosaic$beforeTranslucent(RenderPass pass) {
		if (!MosaicRenderer.needsOpaqueDepth()) {
			return pass;
		}

		pass.close();
		entityMosaic$pass = MosaicRenderer.captureOpaqueDepth();
		return entityMosaic$pass;
	}

	@Inject(method = "executeClassicTransparency", at = @At("RETURN"))
	private void entityMosaic$afterTranslucent(CallbackInfo ci) {
		if (entityMosaic$pass != null) {
			entityMosaic$pass.close();
			entityMosaic$pass = null;
		}
	}
}
