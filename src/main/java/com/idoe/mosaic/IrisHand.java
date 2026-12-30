package com.idoe.mosaic;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

import net.fabricmc.loader.api.FabricLoader;

/**
 * Iris 셰이더가 켜져 있으면 Iris는 자기 손 렌더링 단계가 아닌 손 등록을 모두 취소합니다.
 * 마스크용 등록이 통과하도록 Iris의 단계 표시를 잠시 바꿉니다. (불투명, 반투명 아이템 각각 한 번)
 */
final class IrisHand {
	private static boolean checked;
	private static Object api;
	private static Method inUse;
	private static Object renderer;
	private static Field solid;

	static void submit(Runnable submitHands) {
		if (!shaderInUse()) {
			submitHands.run();
			return;
		}

		try {
			boolean previous = solid.getBoolean(renderer);

			try {
				solid.setBoolean(renderer, true);
				submitHands.run();
				solid.setBoolean(renderer, false);
				submitHands.run();
			} finally {
				solid.setBoolean(renderer, previous);
			}
		} catch (IllegalAccessException e) {
			throw new IllegalStateException(e);
		}
	}

	private static boolean shaderInUse() {
		if (!checked) {
			checked = true;

			if (FabricLoader.getInstance().isModLoaded("iris")) {
				try {
					Class<?> apiClass = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
					api = apiClass.getMethod("getInstance").invoke(null);
					inUse = apiClass.getMethod("isShaderPackInUse");
					Class<?> hand = Class.forName("net.irisshaders.iris.pathways.HandRenderer");
					// 배포판(1.12.3)은 getInstance(), 일부 빌드는 INSTANCE 필드
					try {
						renderer = hand.getMethod("getInstance").invoke(null);
					} catch (NoSuchMethodException e) {
						renderer = hand.getField("INSTANCE").get(null);
					}
					solid = hand.getDeclaredField("renderingSolid");
					solid.setAccessible(true);
				} catch (ReflectiveOperationException e) {
					MosaicMod.LOGGER.warn("Iris 손 연동 실패. 셰이더를 켜면 손 모자이크가 빠집니다.", e);
					solid = null;
				}
			}
		}

		if (solid == null) {
			return false;
		}

		try {
			return (boolean) inUse.invoke(api);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}
}
