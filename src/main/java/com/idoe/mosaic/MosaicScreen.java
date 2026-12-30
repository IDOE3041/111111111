package com.idoe.mosaic;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** 게임 안 설정 창. 바꾸는 즉시 뒤의 화면에 반영됩니다. */
public class MosaicScreen extends Screen {
	private static final int WIDTH = 200;

	public MosaicScreen() {
		super(Component.translatable("entity_mosaic.screen.title"));
	}

	@Override
	protected void init() {
		// 화면 가운데의 대상이 보이도록 왼쪽에 배치
		int x = 10;
		int y = 20;

		addRenderableWidget(new StringWidget(x, y, WIDTH, 12, title, font));

		addRenderableWidget(Button.builder(enabledText(), button -> {
			Config.enabled = !Config.enabled;
			button.setMessage(enabledText());
		}).bounds(x, y + 18, WIDTH, 20).build());

		addRenderableWidget(new SizeSlider(x, y + 42));

		addRenderableWidget(Button.builder(styleText(), button -> {
			Config.black = !Config.black;
			button.setMessage(styleText());
		}).bounds(x, y + 66, WIDTH, 20).build());

		addRenderableWidget(Button.builder(Component.translatable("entity_mosaic.entities.open"),
				_ -> minecraft.gui.setScreen(new EntityScreen(this)))
				.bounds(x, y + 90, WIDTH, 20).build());

		addRenderableWidget(Button.builder(Component.translatable("gui.done"), _ -> onClose())
				.bounds(x, y + 120, WIDTH, 20).build());
	}

	private static Component enabledText() {
		return Component.translatable(Config.enabled ? "entity_mosaic.on" : "entity_mosaic.off");
	}

	private static Component styleText() {
		return Component.translatable(Config.black ? "entity_mosaic.style.black" : "entity_mosaic.style.mosaic");
	}

	// 모자이크를 바로 확인할 수 있게 배경을 흐리거나 어둡게 하지 않음
	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void removed() {
		Config.save();
	}

	private static final class SizeSlider extends AbstractSliderButton {
		private static final int MIN = 2;
		private static final int MAX = 64;

		SizeSlider(int x, int y) {
			super(x, y, WIDTH, 20, Component.empty(), (Math.clamp(Config.size, MIN, MAX) - MIN) / (double) (MAX - MIN));
			updateMessage();
		}

		@Override
		protected void updateMessage() {
			setMessage(Component.translatable("entity_mosaic.size", Config.size));
		}

		@Override
		protected void applyValue() {
			Config.size = MIN + (int) Math.round(value * (MAX - MIN));
		}
	}
}
