package com.idoe.mosaic.mixin;

import com.idoe.mosaic.Reveal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.Minecraft;

@Mixin(Minecraft.class)
public class MinecraftMixin {
	// 모자이크를 푸는 클릭이면 원래의 우클릭 동작을 하지 않음 → 서버로 아무것도 보내지 않음
	@Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
	private void entityMosaic$reveal(CallbackInfo ci) {
		if (Reveal.onUse()) {
			ci.cancel();
		}
	}
}
