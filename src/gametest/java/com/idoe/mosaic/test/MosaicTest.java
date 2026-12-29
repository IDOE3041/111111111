package com.idoe.mosaic.test;

import com.idoe.mosaic.Config;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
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
			world.getServer().runCommand("/summon minecraft:creeper 0 100 5 {NoAI:1b}");
			world.getServer().runCommand("/setblock 2 100 5 minecraft:chest");
			// 벽 뒤의 돼지: 모자이크되면 안 됨
			world.getServer().runCommand("/fill 3 100 6 6 103 6 minecraft:oak_planks");
			world.getServer().runCommand("/summon minecraft:pig 5 100 8 {NoAI:1b}");
			// 유리 뒤의 양은 모자이크, 벽에 반쯤 가려진 소는 보이는 부분만
			world.getServer().runCommand("/fill -5 100 4 -4 102 4 minecraft:glass");
			world.getServer().runCommand("/summon minecraft:sheep -5 100 6 {NoAI:1b}");
			world.getServer().runCommand("/summon minecraft:cow 3 100 7 {NoAI:1b}");
			world.getServer().runCommand("/item replace entity @a weapon.mainhand with minecraft:diamond_sword");
			world.getConnection().waitForChunksRender();
			context.waitTicks(40);
			world.getServer().runCommand("/particle minecraft:flame -1 102 4 0.3 0.3 0.3 0 40 force");
			context.waitTicks(3);
			context.takeScreenshot("on");
			context.runOnClient(_ -> Config.hand = false);
			context.waitTicks(1);
			context.takeScreenshot("world-only");
			context.runOnClient(_ -> {
				Config.hand = true;
				Config.entities = false;
				Config.blockEntities = false;
				Config.particles = false;
			});
			context.waitTicks(1);
			context.takeScreenshot("hand-only");
			context.runOnClient(_ -> Config.enabled = false);
			context.waitTicks(5);
			context.takeScreenshot("off");
		}
	}
}
