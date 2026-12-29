package com.idoe.mosaic;

import com.mojang.blaze3d.platform.InputConstants;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;

public class MosaicMod implements ClientModInitializer {
	public static final String ID = "entity_mosaic";
	public static final Logger LOGGER = LoggerFactory.getLogger(ID);

	@Override
	public void onInitializeClient() {
		Config.load();
		MosaicRenderer.init();
		LevelRenderEvents.END_MAIN.register(context -> MosaicRenderer.setTerrain(context.sectionsToRender()));

		KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(ID, "main"));
		KeyMapping toggle = KeyMappingHelper.registerKeyMapping(
				new KeyMapping("key.entity_mosaic.toggle", InputConstants.KEY_N, category));

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (toggle.consumeClick()) {
				Config.enabled = !Config.enabled;
				Config.save();

				if (client.player != null) {
					client.player.sendOverlayMessage(
							Component.translatable(Config.enabled ? "entity_mosaic.on" : "entity_mosaic.off"));
				}
			}
		});
	}
}
