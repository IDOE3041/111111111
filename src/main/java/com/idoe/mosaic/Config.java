package com.idoe.mosaic;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

import net.fabricmc.loader.api.FabricLoader;

/** config/entity_mosaic.properties */
public final class Config {
	public static boolean enabled = true;
	public static boolean entities = true;
	public static boolean blockEntities = true;
	public static boolean particles = true;
	public static boolean hand = true;
	public static boolean nameTags = true;
	public static boolean black = false;
	public static int size = 12;

	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("entity_mosaic.properties");

	public static void load() {
		Properties p = new Properties();

		if (Files.exists(FILE)) {
			try (Reader r = Files.newBufferedReader(FILE)) {
				p.load(r);
			} catch (IOException | IllegalArgumentException e) {
				MosaicMod.LOGGER.warn("설정 파일을 읽지 못했습니다", e);
			}
		}

		enabled = Boolean.parseBoolean(p.getProperty("enabled", "true"));
		entities = Boolean.parseBoolean(p.getProperty("entities", "true"));
		blockEntities = Boolean.parseBoolean(p.getProperty("blockEntities", "true"));
		particles = Boolean.parseBoolean(p.getProperty("particles", "true"));
		hand = Boolean.parseBoolean(p.getProperty("hand", "true"));

		nameTags = Boolean.parseBoolean(p.getProperty("nameTags", "true"));

		black = Boolean.parseBoolean(p.getProperty("black", "false"));

		try {
			size = Math.clamp(Integer.parseInt(p.getProperty("size", "12").trim()), 2, 128);
		} catch (NumberFormatException e) {
			size = 12;
		}

		save();
	}

	public static void save() {
		Properties p = new Properties();
		p.setProperty("enabled", Boolean.toString(enabled));
		p.setProperty("entities", Boolean.toString(entities));
		p.setProperty("blockEntities", Boolean.toString(blockEntities));
		p.setProperty("particles", Boolean.toString(particles));
		p.setProperty("hand", Boolean.toString(hand));
		p.setProperty("nameTags", Boolean.toString(nameTags));
		p.setProperty("black", Boolean.toString(black));
		p.setProperty("size", Integer.toString(size));

		try (Writer w = Files.newBufferedWriter(FILE)) {
			p.store(w, "Entity Mosaic (size = mosaic block size in pixels)");
		} catch (IOException e) {
			MosaicMod.LOGGER.warn("설정 파일을 저장하지 못했습니다", e);
		}
	}
}
