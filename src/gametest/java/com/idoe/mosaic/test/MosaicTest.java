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
			world.getConnection().waitForChunksRender();
			context.waitTicks(40);
			context.takeScreenshot("on");
			context.runOnClient(_ -> Config.enabled = false);
			context.waitTicks(5);
			context.takeScreenshot("off");
		}
	}
}
