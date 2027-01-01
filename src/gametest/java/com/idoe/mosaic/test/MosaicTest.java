package com.idoe.mosaic.test;

import java.nio.file.Files;
import java.nio.file.Path;

import com.idoe.mosaic.Config;
import com.idoe.mosaic.EntityScreen;
import com.idoe.mosaic.MosaicScreen;
import com.idoe.mosaic.Reveal;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.CameraType;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

public class MosaicTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getServer().runCommand("/time set noon");
			world.getServer().runCommand("/fill -8 99 -8 8 99 12 minecraft:stone");
			world.getServer().runCommand("/fill -8 100 -8 8 106 12 minecraft:air");
			world.getServer().runCommand("/tp @a 0 100 0 0 10");
			world.getServer().runCommand("/summon minecraft:cow -2 100 5 {NoAI:1b}");
			world.getServer().runCommand("/summon minecraft:creeper 0 100 5 {NoAI:1b,CustomName:\"Creeper\",CustomNameVisible:1b}");
			world.getServer().runCommand("/setblock 2 100 5 minecraft:chest");
			// 벽 뒤의 돼지: 모자이크되면 안 됨
			world.getServer().runCommand("/fill 3 100 6 6 103 6 minecraft:oak_planks");
			world.getServer().runCommand("/summon minecraft:pig 5 100 8 {NoAI:1b,CustomName:\"HiddenPig\",CustomNameVisible:1b}");
			// 유리 뒤의 양은 모자이크, 벽에 반쯤 가려진 소는 보이는 부분만
			world.getServer().runCommand("/fill -5 100 4 -4 102 4 minecraft:blue_stained_glass");
			world.getServer().runCommand("/setblock -5 100 5 minecraft:stone_slab");
			world.getServer().runCommand("/summon minecraft:sheep -5 100 6 {NoAI:1b}");
			world.getServer().runCommand("/summon minecraft:cow 3 100 7 {NoAI:1b}");
			world.getServer().runCommand("/item replace entity @a weapon.mainhand with minecraft:diamond_sword");
			// 벽 바로 뒤의 플레이어 모양
			world.getServer().runCommand("/summon minecraft:mannequin 4 100 7");
			// 색유리 뒤, 벽에 붙은 그림
			world.getServer().runCommand("/fill 0 102 9 3 105 9 minecraft:stone_bricks");
			world.getServer().runCommand("/fill -1 102 7 4 105 7 minecraft:red_stained_glass");
			world.getServer().runCommand("/summon minecraft:painting 1 103 8 {facing:2b,variant:\"minecraft:pool\"}");
			// 글자가 있는 표지판
			world.getServer().runCommand("/setblock -1 100 3 minecraft:oak_sign[rotation=8]{front_text:{messages:[\"SIGN\",\"TEXT\",\"HERE\",\"\"]}}");
			// 방벽 뒤의 크리퍼, 신호기 뒤의 상자
			world.getServer().runCommand("/fill 0 100 4 0 102 4 minecraft:barrier");
			world.getServer().runCommand("/setblock 2 100 4 minecraft:beacon");
			world.getConnection().waitForChunksRender();
			context.waitTicks(40);
			world.getServer().runCommand("/particle minecraft:flame -1 102 4 0.3 0.3 0.3 0 40 force");
			context.waitTicks(3);
			context.takeScreenshot("sodium-on");
			context.runOnClient(_ -> enableShaders());
			context.waitTicks(60);
			world.getConnection().waitForChunksRender();
			world.getServer().runCommand("/particle minecraft:flame -1 102 4 0.3 0.3 0.3 0 40 force");
			context.waitTicks(3);
			context.takeScreenshot("iris-on");
			context.runOnClient(client -> {
				Config.black = true;
				Config.size = 24;
				client.gui.setScreen(new MosaicScreen());
			});
			context.waitTicks(5);
			context.takeScreenshot("menu-black");
			context.runOnClient(client -> {
				client.gui.setScreen(null);
				Config.black = false;
				Config.size = 12;
			});
			context.runOnClient(client -> client.gui.setScreen(new EntityScreen(new MosaicScreen())));
			context.waitTicks(3);
			context.clickScreenButton("entity_mosaic.entities.all_off");
			context.waitTicks(2);
			context.takeScreenshot("entities-all-off");
			context.runOnClient(client -> client.gui.setScreen(null));
			context.waitTicks(5);
			context.takeScreenshot("world-all-off");
			context.runOnClient(_ -> {
				Config.disabledEntities.clear();
				Config.disabledEntities.add("minecraft:creeper");
			});
			context.waitTicks(5);
			context.takeScreenshot("creeper-off");
			context.runOnClient(client -> client.gui.setScreen(new MosaicScreen()));
			context.waitTicks(3);
			context.takeScreenshot("menu");
			context.runOnClient(client -> {
				client.gui.setScreen(null);
				Config.disabledEntities.clear();
				Config.hand = Config.particles = Config.chests = Config.signs = Config.otherBlocks = Config.nameTags = false;
			});
			world.getServer().runCommand("/particle minecraft:flame -1 102 4 0.3 0.3 0.3 0 40 force");
			context.waitTicks(3);
			context.takeScreenshot("others-off");
			context.runOnClient(_ -> Config.hand = Config.particles = Config.chests = Config.signs = Config.otherBlocks = Config.nameTags = true);
			context.runOnClient(_ -> Config.chests = false);
			context.waitTicks(3);
			context.takeScreenshot("chests-off");
			context.runOnClient(_ -> {
				Config.chests = true;
				Config.signs = false;
			});
			context.waitTicks(3);
			context.takeScreenshot("signs-off");
			context.runOnClient(_ -> Config.signs = true);
			// M 키로 클릭 모드 켜기
			context.getInput().pressKey(InputConstants.KEY_M);
			context.waitTicks(3);
			// 크리퍼 머리 위 허공을 우클릭: 변화 없어야 함
			world.getServer().runCommand("/tp @a 0 100 2.5 0 -6");
			context.waitTicks(20);
			context.getInput().pressKey(options -> options.keyUse);
			context.waitTicks(10);
			context.takeScreenshot("click-miss");
			world.getServer().runCommand("/tp @a 0 100 2.5 0 14");
			context.waitTicks(20);
			context.takeScreenshot("click-before");
			context.getInput().pressKey(options -> options.keyUse);
			context.waitTicks(2);
			context.takeScreenshot("click-swing");
			context.waitTicks(10);
			context.takeScreenshot("click-unmosaic");
			// 다시 누르면 다시 모자이크
			context.getInput().pressKey(options -> options.keyUse);
			context.waitTicks(10);
			context.takeScreenshot("click-remosaic");
			// 누른 채로 있어도 한 번만 뒤집혀야 함
			context.getInput().holdKey(options -> options.keyUse);
			context.waitTicks(30);
			context.takeScreenshot("hold-once");
			context.getInput().releaseKey(options -> options.keyUse);
			// N으로 껐다 켜면 초기화
			context.getInput().pressKey(InputConstants.KEY_N);
			context.waitTicks(5);
			context.getInput().pressKey(InputConstants.KEY_N);
			context.waitTicks(20);
			context.takeScreenshot("n-reset");
			// 누른 채로 시선을 돌려 여러 대상: 크리퍼 → 소
			context.getInput().holdKey(options -> options.keyUse);
			context.waitTicks(10);
			world.getServer().runCommand("/tp @a 0 100 2.5 34 14");
			context.waitTicks(15);
			context.takeScreenshot("drag-cow");
			context.getInput().releaseKey(options -> options.keyUse);
			world.getServer().runCommand("/tp @a 0 100 0 0 10");
			context.waitTicks(20);
			context.takeScreenshot("drag-result");
			context.runOnClient(_ -> {
				Reveal.clear();
				// 목록에서 끈 크리퍼도 누르면 모자이크
				Config.disabledEntities.add("minecraft:creeper");
			});
			world.getServer().runCommand("/tp @a 0 100 2.5 0 14");
			context.waitTicks(20);
			context.takeScreenshot("listoff-before");
			context.getInput().pressKey(options -> options.keyUse);
			context.waitTicks(10);
			context.takeScreenshot("listoff-after");
			// N 모자이크를 끈 상태: 누른 것만 모자이크
			context.runOnClient(_ -> Config.disabledEntities.clear());
			context.getInput().pressKey(InputConstants.KEY_N);
			context.waitTicks(20);
			context.takeScreenshot("noff-before");
			context.getInput().pressKey(options -> options.keyUse);
			context.waitTicks(10);
			context.takeScreenshot("noff-creeper");
			// 상자
			world.getServer().runCommand("/tp @a 0 100 2.5 -34 18");
			context.waitTicks(20);
			context.takeScreenshot("noff-chest-before");
			context.getInput().pressKey(options -> options.keyUse);
			context.waitTicks(10);
			context.takeScreenshot("noff-chest-after");
			context.getInput().pressKey(InputConstants.KEY_N);
			context.waitTicks(5);
			// 3인칭의 자기 자신
			world.getServer().runCommand("/tp @a 0 100 0 0 15");
			context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_BACK));
			context.waitTicks(20);
			context.takeScreenshot("self-on");
			context.runOnClient(_ -> {
				Config.self = false;
				Config.disabledEntities.clear();
			});
			context.waitTicks(5);
			context.takeScreenshot("self-off");
			context.runOnClient(client -> {
				Config.self = true;
				client.options.setCameraType(CameraType.FIRST_PERSON);
			});
			// 표지판
			world.getServer().runCommand("/tp @a -0.5 100 1.5 0 21");
			context.waitTicks(20);
			context.takeScreenshot("sign-before");
			context.getInput().pressKey(options -> options.keyUse);
			context.waitTicks(10);
			context.takeScreenshot("sign-after");
			// M으로 클릭 모드를 끄면 초기화
			context.getInput().pressKey(InputConstants.KEY_M);
			world.getServer().runCommand("/tp @a 0 100 2.5 0 14");
			context.waitTicks(20);
			context.takeScreenshot("reveal-reset");
			// 자는 플레이어만: 깨어 있는 마네킹은 선명, 누운 마네킹은 모자이크, 소와 여우는 그대로 모자이크
			world.getServer().runCommand("/summon minecraft:mannequin -1.5 100 -6 {pose:\"sleeping\"}");
			world.getServer().runCommand("/summon minecraft:mannequin 1.5 100 -5");
			world.getServer().runCommand("/summon minecraft:fox 0 100 -4 {NoAI:1b,Sleeping:1b}");
			world.getServer().runCommand("/summon minecraft:cow 3 100 -6 {NoAI:1b}");
			world.getServer().runCommand("/tp @a 0 100 -1 180 20");
			context.waitTicks(30);
			context.takeScreenshot("sleep-option-off");
			context.runOnClient(_ -> Config.sleepingOnly = true);
			context.waitTicks(5);
			context.takeScreenshot("sleep-option-on");
			context.runOnClient(client -> client.gui.setScreen(new MosaicScreen()));
			context.waitTicks(3);
			context.takeScreenshot("sleep-menu");
			context.runOnClient(client -> client.gui.setScreen(null));
			// 침대에서 실제로 자는 자기 자신
			world.getServer().runCommand("/time set midnight");
			world.getServer().runCommand("/fill -2 99 -42 2 99 -36 minecraft:stone");
			world.getServer().runCommand("/setblock 0 100 -39 minecraft:red_bed[facing=north,part=foot]");
			world.getServer().runCommand("/setblock 0 100 -40 minecraft:red_bed[facing=north,part=head]");
			world.getServer().runCommand("/tp @a 0.5 100 -37.5 180 40");
			context.waitTicks(40);
			context.getInput().pressKey(options -> options.keyUse);
			context.waitTicks(10);
			context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_BACK));
			context.waitTicks(20);
			context.takeScreenshot("bed-sleeping");
			context.runOnClient(client -> {
				Config.sleepingOnly = false;
				client.options.setCameraType(CameraType.FIRST_PERSON);
				client.gui.setScreen(null);
			});
			world.getServer().runCommand("/time set noon");
			// 우클릭 해제(클릭 모드와 별개): 풀기만 하고, 다시 눌러도 모자이크되지 않음
			context.runOnClient(_ -> {
				Config.reveal = true;
				Reveal.clear();
			});
			world.getServer().runCommand("/tp @a 0 100 2.5 0 14");
			context.waitTicks(40);
			context.takeScreenshot("reveal-before");
			context.getInput().pressKey(options -> options.keyUse);
			context.waitTicks(10);
			context.takeScreenshot("reveal-after");
			context.getInput().pressKey(options -> options.keyUse);
			context.waitTicks(10);
			context.takeScreenshot("reveal-again");
			context.runOnClient(client -> client.gui.setScreen(new MosaicScreen()));
			context.waitTicks(3);
			context.takeScreenshot("reveal-menu");
			context.runOnClient(client -> {
				client.gui.setScreen(null);
				Config.reveal = false;
				Reveal.clear();
			});
			world.getServer().runCommand("/tp @a 0 100 0 0 10");
			context.waitTicks(20);
			context.runOnClient(_ -> Config.enabled = false);
			context.waitTicks(3);
			context.takeScreenshot("iris-off");
			context.runOnClient(_ -> Config.enabled = false);
			context.waitTicks(5);
			context.takeScreenshot("off");
		}
	}

	/** 아무 효과 없는 셰이더팩을 만들어 Iris에서 켭니다. */
	private static void enableShaders() {
		try {
			Path dir = FabricLoader.getInstance().getGameDir().resolve("shaderpacks/plain/shaders");
			Files.createDirectories(dir);
			Files.writeString(dir.resolve("final.vsh"), "#version 120\nvarying vec2 uv;\nvoid main() { gl_Position = ftransform(); uv = gl_MultiTexCoord0.xy; }\n");
			Files.writeString(dir.resolve("final.fsh"), "#version 120\nuniform sampler2D colortex0;\nvarying vec2 uv;\nvoid main() { gl_FragColor = texture2D(colortex0, uv); }\n");

			Class<?> iris = Class.forName("net.irisshaders.iris.Iris");
			Object config = iris.getMethod("getIrisConfig").invoke(null);
			config.getClass().getMethod("setShaderPackName", String.class).invoke(config, "plain");
			Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
			Object apiConfig = api.getMethod("getConfig").invoke(api.getMethod("getInstance").invoke(null));
			Class.forName("net.irisshaders.iris.api.v0.IrisApiConfig")
					.getMethod("setShadersEnabledAndApply", boolean.class).invoke(apiConfig, true);
		} catch (Exception e) {
			throw new RuntimeException(e);
		}
	}
}
