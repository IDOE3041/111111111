package com.idoe.mosaic;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;

import net.fabricmc.loader.api.FabricLoader;

/** config/entity_mosaic.properties */
public final class Config {
	public static boolean enabled = true;
	public static boolean entities = true;
	public static boolean chests = true;
	public static boolean signs = true;
	public static boolean otherBlocks = true;
	public static boolean particles = true;
	public static boolean hand = true;
	public static boolean nameTags = true;
	/** 3인칭(F5)에서 보이는 자기 자신 */
	public static boolean self = true;
	public static boolean black = false;
	/** 우클릭 동작: 끔, 모자이크 풀기, 클릭한 대상만 모자이크하기 */
	public enum ClickMode { OFF, REVEAL, HIDE }

	public static ClickMode clickMode = ClickMode.OFF;
	public static int size = 12;
	/** 모자이크하지 않을 엔티티 id. 새로 생기는 엔티티는 자동으로 켜짐 */
	public static final Set<String> disabledEntities = new TreeSet<>();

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
		// 예전 설정의 blockEntities=false는 세 항목 모두 끔으로 이어받음
		String blocks = p.getProperty("blockEntities", "true");
		chests = Boolean.parseBoolean(p.getProperty("chests", blocks));
		signs = Boolean.parseBoolean(p.getProperty("signs", blocks));
		otherBlocks = Boolean.parseBoolean(p.getProperty("otherBlocks", blocks));
		particles = Boolean.parseBoolean(p.getProperty("particles", "true"));
		hand = Boolean.parseBoolean(p.getProperty("hand", "true"));

		nameTags = Boolean.parseBoolean(p.getProperty("nameTags", "true"));

		black = Boolean.parseBoolean(p.getProperty("black", "false"));

		disabledEntities.clear();

		for (String id : p.getProperty("disabledEntities", "").split(",")) {
			if (!id.isBlank()) {
				disabledEntities.add(id.trim());
			}
		}

		// 예전 설정의 clickReveal=true는 풀기 모드로 이어받음
		String mode = p.getProperty("clickMode",
				Boolean.parseBoolean(p.getProperty("clickReveal")) ? "REVEAL" : "OFF");

		try {
			clickMode = ClickMode.valueOf(mode.trim().toUpperCase(Locale.ROOT));
		} catch (IllegalArgumentException e) {
			clickMode = ClickMode.OFF;
		}

		self = Boolean.parseBoolean(p.getProperty("self", "true"));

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
		p.setProperty("chests", Boolean.toString(chests));
		p.setProperty("signs", Boolean.toString(signs));
		p.setProperty("otherBlocks", Boolean.toString(otherBlocks));
		p.setProperty("particles", Boolean.toString(particles));
		p.setProperty("hand", Boolean.toString(hand));
		p.setProperty("nameTags", Boolean.toString(nameTags));
		p.setProperty("black", Boolean.toString(black));
		p.setProperty("disabledEntities", String.join(",", disabledEntities));
		p.setProperty("clickMode", clickMode.name());
		p.setProperty("self", Boolean.toString(self));
		p.setProperty("size", Integer.toString(size));

		try (Writer w = Files.newBufferedWriter(FILE)) {
			p.store(w, "Entity Mosaic (size = mosaic block size in pixels)");
		} catch (IOException e) {
			MosaicMod.LOGGER.warn("설정 파일을 저장하지 못했습니다", e);
		}
	}
}
