package com.idoe.mosaic;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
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
	/** 플레이어와 마네킹은 자는 자세일 때만 모자이크 */
	public static boolean sleepingOnly = false;
	public static boolean black = false;
	/** 우클릭 해제: 모자이크된 대상을 우클릭하면 풀기만 함 */
	public static boolean reveal = false;
	/** 클릭 모드: 켜져 있으면 우클릭한 대상의 모자이크 여부를 뒤집음 */
	public static boolean clickMode = false;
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

		sleepingOnly = Boolean.parseBoolean(p.getProperty("sleepingOnly", "false"));
		black = Boolean.parseBoolean(p.getProperty("black", "false"));

		disabledEntities.clear();

		for (String id : p.getProperty("disabledEntities", "").split(",")) {
			if (!id.isBlank()) {
				disabledEntities.add(id.trim());
			}
		}

		reveal = Boolean.parseBoolean(p.getProperty("reveal", "false"));
		clickMode = Boolean.parseBoolean(p.getProperty("clickMode", "false"));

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
		p.setProperty("sleepingOnly", Boolean.toString(sleepingOnly));
		p.setProperty("black", Boolean.toString(black));
		p.setProperty("disabledEntities", String.join(",", disabledEntities));
		p.setProperty("reveal", Boolean.toString(reveal));
		p.setProperty("clickMode", Boolean.toString(clickMode));
		p.setProperty("self", Boolean.toString(self));
		p.setProperty("size", Integer.toString(size));

		try (Writer w = Files.newBufferedWriter(FILE)) {
			p.store(w, "Entity Mosaic (size = mosaic block size in pixels)");
		} catch (IOException e) {
			MosaicMod.LOGGER.warn("설정 파일을 저장하지 못했습니다", e);
		}
	}
}
