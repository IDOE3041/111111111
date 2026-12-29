package com.idoe.mosaic.mixin;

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
}
