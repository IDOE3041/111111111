package com.idoe.mosaic;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;

/** 모자이크할 엔티티를 고르는 창. 검색하고, 페이지를 넘기며, 하나씩 켜고 끕니다. */
public class EntityScreen extends Screen {
	private static final int CELL_WIDTH = 120;
	private static final int ROW = 22;
	private static final int TOP = 66;

	private final Screen parent;
	private final List<EntityType<?>> all = new ArrayList<>();
	private final List<AbstractWidget> cells = new ArrayList<>();
	private String query = "";
	private int page;
	private int pages = 1;
	private StringWidget pageLabel;

	public EntityScreen(Screen parent) {
		super(Component.translatable("entity_mosaic.entities.title"));
		this.parent = parent;
		BuiltInRegistries.ENTITY_TYPE.forEach(all::add);
		all.sort(Comparator.comparing(type -> type.getDescription().getString()));
	}

	@Override
	protected void init() {
		int center = width / 2;
		cells.clear();

		addRenderableWidget(new StringWidget(center - font.width(title) / 2, 8, font.width(title), 12, title, font));

		EditBox search = new EditBox(font, center - 185, 24, 150, 18, Component.translatable("entity_mosaic.entities.search"));
		search.setHint(Component.translatable("entity_mosaic.entities.search"));
		search.setValue(query);
		search.setResponder(text -> {
			query = text;
			page = 0;
			refresh();
		});
		addRenderableWidget(search);

		addRenderableWidget(Button.builder(Component.translatable("entity_mosaic.entities.all_on"), _ -> {
			Config.disabledEntities.clear();
			refresh();
		}).bounds(center - 30, 23, 105, 20).build());

		addRenderableWidget(Button.builder(Component.translatable("entity_mosaic.entities.all_off"), _ -> {
			all.forEach(type -> Config.disabledEntities.add(id(type)));
			refresh();
		}).bounds(center + 80, 23, 105, 20).build());

		int bottom = height - 26;
		addRenderableWidget(Button.builder(Component.literal("<"), _ -> turn(-1)).bounds(center - 110, bottom, 24, 20).build());
		addRenderableWidget(Button.builder(Component.literal(">"), _ -> turn(1)).bounds(center - 40, bottom, 24, 20).build());
		pageLabel = new StringWidget(center - 82, bottom + 4, 38, 12, Component.empty(), font);
		addRenderableWidget(pageLabel);
		addRenderableWidget(Button.builder(Component.translatable("gui.done"), _ -> onClose())
				.bounds(center + 10, bottom, 100, 20).build());

		refresh();
	}

	/** 검색어와 페이지에 맞춰 엔티티 버튼만 다시 만듭니다. */
	private void refresh() {
		cells.forEach(this::removeWidget);
		cells.clear();

		String needle = query.trim().toLowerCase(Locale.ROOT);
		List<EntityType<?>> found = all.stream()
				.filter(type -> needle.isEmpty() || id(type).contains(needle)
						|| type.getDescription().getString().toLowerCase(Locale.ROOT).contains(needle))
				.toList();

		int columns = Math.clamp((width - 20) / (CELL_WIDTH + 4), 1, 4);
		int rows = Math.max(1, (height - TOP - 34) / ROW);
		int size = columns * rows;
		pages = Math.max(1, (found.size() + size - 1) / size);
		page = Math.clamp(page, 0, pages - 1);
		int left = (width - columns * (CELL_WIDTH + 4) + 4) / 2;

		// 창을 낮게 만든 경우에도 목록은 검색줄 아래, 아래 버튼 위에 놓임
		for (int i = 0; i < size && page * size + i < found.size(); i++) {
			EntityType<?> type = found.get(page * size + i);
			Button cell = Button.builder(label(type), button -> {
				if (!Config.disabledEntities.remove(id(type))) {
					Config.disabledEntities.add(id(type));
				}

				button.setMessage(label(type));
			}).bounds(left + i % columns * (CELL_WIDTH + 4), TOP - 14 + i / columns * ROW, CELL_WIDTH, 20).build();
			cells.add(addRenderableWidget(cell));
		}

		pageLabel.setMessage(Component.literal((page + 1) + "/" + pages));
	}

	private void turn(int step) {
		page = Math.floorMod(page + step, pages);
		refresh();
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		if (scrollY != 0) {
			turn(scrollY < 0 ? 1 : -1);
			return true;
		}

		return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
	}

	private static String id(EntityType<?> type) {
		return BuiltInRegistries.ENTITY_TYPE.getKey(type).toString();
	}

	private static Component label(EntityType<?> type) {
		boolean on = !Config.disabledEntities.contains(id(type));
		return Component.literal(on ? "✔ " : "✘ ").append(type.getDescription())
				.withStyle(on ? ChatFormatting.GREEN : ChatFormatting.GRAY);
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(parent);
	}

	@Override
	public void removed() {
		Config.save();
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
