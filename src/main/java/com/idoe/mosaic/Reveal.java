package com.idoe.mosaic;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** 우클릭으로 모자이크를 푼 대상 목록. 내 화면에만 적용되고 저장하지 않습니다. */
public final class Reveal {
	/** 조준점에 있는 대상. 엔티티 id 또는 블록 위치 */
	record Target(UUID entity, BlockPos block, double distance, long time) { }

	private static final Set<UUID> entities = new HashSet<>();
	private static final Set<BlockPos> blocks = new HashSet<>();
	private static ClientLevel level;
	/** 화면에 그려진 모델을 기준으로 조준점에서 찾은 대상 */
	private static Target aimed;
	/** 해제한 클릭을 누르고 있는 동안에는 원래 동작도 막음 */
	private static boolean holding;

	public static void clear() {
		entities.clear();
		blocks.clear();
		aimed = null;
	}

	static void tick(Minecraft mc) {
		if (mc.level != level) {
			level = mc.level;
			clear();
		}

		if (holding && !mc.options.keyUse.isDown()) {
			holding = false;
		}
	}

	static boolean isRevealed(UUID id) {
		return id != null && entities.contains(id);
	}

	static boolean isRevealed(BlockPos pos) {
		return blocks.contains(pos);
	}

	static void aim(Target target) {
		aimed = target;
	}

	public static boolean onUse() {
		// 누르고 있는 동안에는 게임이 매 틱 호출하므로, 시선을 돌려 닿는 대상을 차례로 해제
		Minecraft mc = Minecraft.getInstance();

		if (!Config.clickReveal || !Config.enabled || mc.player == null || mc.level == null) {
			return holding;
		}

		Target target = aimed != null && System.nanoTime() - aimed.time() < 300_000_000L ? aimed : null;

		// 상자나 표지판은 게임이 조준한 블록도 대상으로 인정 (표지판 판처럼 따로 그려지는 부분 포함)
		if (mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
				&& MosaicRenderer.isMosaicBlock(mc.level, hit.getBlockPos())) {
			double distance = hit.getLocation().distanceTo(mc.player.getEyePosition());

			if (target == null || distance < target.distance()) {
				target = new Target(null, hit.getBlockPos(), distance, 0);
			}
		}

		if (target == null) {
			return holding;
		}

		if (target.entity() != null) {
			if (!entities.add(target.entity())) {
				return holding;
			}
		} else if (!reveal(mc.level, target.block())) {
			return holding;
		}

		aimed = null;
		holding = true;
		// 클라이언트에서의 휘두르기는 서버로 전송되지 않음
		mc.player.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, false);
		return true;
	}

	private static boolean reveal(ClientLevel level, BlockPos pos) {
		if (!blocks.add(pos.immutable())) {
			return false;
		}

		// 큰 상자는 양쪽을 함께 해제
		BlockState state = level.getBlockState(pos);

		if (state.getBlock() instanceof ChestBlock && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
			blocks.add(ChestBlock.getConnectedBlockPos(pos, state).immutable());
		}

		return true;
	}
}
