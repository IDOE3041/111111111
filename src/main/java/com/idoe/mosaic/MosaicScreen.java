package com.idoe.mosaic;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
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
		int y = 6;

		addRenderableWidget(new StringWidget(x, y, WIDTH, 12, title, font));

		int right = x + WIDTH / 2 + 2;
		int half = WIDTH / 2 - 2;

		addRenderableWidget(Button.builder(enabledText(), button -> {
			Config.enabled = !Config.enabled;
			Reveal.clear();
			button.setMessage(enabledText());
		}).bounds(x, y + 18, half, 20).build());

		addRenderableWidget(Button.builder(styleText(), button -> {
			Config.black = !Config.black;
			button.setMessage(styleText());
		}).bounds(right, y + 18, half, 20).build());

		addRenderableWidget(new SizeSlider(x, y + 42));

		addToggle(x, y + 66, "hand", () -> Config.hand, value -> Config.hand = value);
		addToggle(right, y + 66, "particles", () -> Config.particles, value -> Config.particles = value);
		addToggle(x, y + 90, "name_tags", () -> Config.nameTags, value -> Config.nameTags = value);
		addToggle(right, y + 90, "chests", () -> Config.chests, value -> Config.chests = value);
		addToggle(x, y + 114, "signs", () -> Config.signs, value -> Config.signs = value);
		addToggle(right, y + 114, "other_blocks", () -> Config.otherBlocks, value -> Config.otherBlocks = value);

		// 우클릭 해제와 클릭 모드는 따로이며, 바꿀 때마다 클릭으로 고른 대상은 초기화
		addToggle(x, y + 138, "reveal", () -> Config.reveal, value -> {
			Config.reveal = value;
			Reveal.clear();
		});
		addRenderableWidget(Button.builder(clickText(), button -> {
			Config.clickMode = !Config.clickMode;
			Reveal.clear();
			button.setMessage(clickText());
		}).bounds(right, y + 138, half, 20).build());

		addToggle(x, y + 162, "self", () -> Config.self, value -> Config.self = value);
		addToggle(right, y + 162, "sleeping_only", () -> Config.sleepingOnly, value -> Config.sleepingOnly = value);

		addRenderableWidget(Button.builder(Component.translatable("entity_mosaic.entities.open"),
				_ -> minecraft.gui.setScreen(new EntityScreen(this)))
				.bounds(x, y + 186, WIDTH, 20).build());

		addRenderableWidget(Button.builder(Component.translatable("gui.done"), _ -> onClose())
				.bounds(x, y + 210, WIDTH, 20).build());
	}

	/** 손, 파티클 등 종류별 켜기/끄기 버튼 */
	private void addToggle(int x, int y, String key, BooleanSupplier get, Consumer<Boolean> set) {
		Supplier<Component> text = () -> Component.translatable("entity_mosaic.target." + key,
				CommonComponents.optionStatus(get.getAsBoolean()));

		addRenderableWidget(Button.builder(text.get(), button -> {
			set.accept(!get.getAsBoolean());
			button.setMessage(text.get());
		}).bounds(x, y, WIDTH / 2 - 2, 20).build());
	}

	private static Component clickText() {
		return Component.translatable(Config.clickMode ? "entity_mosaic.click.on" : "entity_mosaic.click.off");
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
