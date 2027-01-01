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

/** 우클릭 해제나 클릭 모드에서 모자이크 여부를 뒤집은 대상 목록. 내 화면에만 적용되고 저장하지 않습니다. */
public final class Reveal {
	/** 조준점에 있는 대상. 엔티티 id 또는 블록 위치 */
	record Target(UUID entity, BlockPos block, boolean mosaiced, double distance, long time) { }

	private static final Set<UUID> entities = new HashSet<>();
	private static final Set<BlockPos> blocks = new HashSet<>();
	/** 지금 누르고 있는 동안 이미 뒤집은 대상 (한 번 누를 때 대상마다 한 번만) */
	private static final Set<Object> held = new HashSet<>();
	private static ClientLevel level;
	/** 화면에 그려진 모델을 기준으로 조준점에서 찾은 대상 */
	private static Target aimed;
	/** 대상을 누른 클릭을 누르고 있는 동안에는 원래 동작도 막음 */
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

	static boolean isMarked(UUID id) {
		return id != null && entities.contains(id);
	}

	static boolean isMarked(BlockPos pos) {
		return blocks.contains(pos);
	}

	static void aim(Target target) {
		aimed = target;
	}

	public static boolean onUse() {
		// 누르고 있는 동안에는 게임이 매 틱 호출하므로, 시선을 돌려 닿는 대상을 차례로 뒤집음
		Minecraft mc = Minecraft.getInstance();

		if (!MosaicRenderer.picking() || mc.player == null || mc.level == null) {
			return holding;
		}

		if (!holding) {
			held.clear();
		}

		Target target = aimed != null && System.nanoTime() - aimed.time() < 300_000_000L ? aimed : null;

		// 표지판의 판은 따로 그려지므로, 게임이 조준한 블록이 표지판이면 대상으로 인정
		if (mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
				&& MosaicRenderer.isClickableSign(mc.level, hit.getBlockPos())) {
			double distance = hit.getLocation().distanceTo(mc.player.getEyePosition());

			if (target == null || distance < target.distance()) {
				target = new Target(null, hit.getBlockPos(),
						MosaicRenderer.isSignMosaiced(hit.getBlockPos()), distance, 0);
			}
		}

		if (target == null) {
			return holding;
		}

		Object key = target.entity() != null ? target.entity() : target.block();
		// 우클릭 해제만 켜져 있으면 모자이크된 대상을 풀기만 하고, 나머지는 원래 동작
		boolean flipped = target.entity() != null ? entities.contains(target.entity()) : blocks.contains(target.block());

		if (!Config.clickMode && !held.contains(key) && (!target.mosaiced() || flipped)) {
			return holding;
		}

		holding = true;

		// 같은 대상은 키를 뗐다가 다시 눌러야 또 뒤집힘
		if (!held.add(key)) {
			return true;
		}

		if (target.entity() != null) {
			flip(entities, target.entity());
		} else {
			flip(mc.level, target.block());
		}

		// 클라이언트에서의 휘두르기는 서버로 전송되지 않음
		mc.player.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, false);
		return true;
	}

	private static <T> void flip(Set<T> set, T value) {
		if (!set.remove(value)) {
			set.add(value);
		}
	}

	private static void flip(ClientLevel level, BlockPos pos) {
		boolean add = !blocks.contains(pos);
		set(pos.immutable(), add);

		// 큰 상자는 양쪽을 함께
		BlockState state = level.getBlockState(pos);

		if (state.getBlock() instanceof ChestBlock && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
			BlockPos other = ChestBlock.getConnectedBlockPos(pos, state).immutable();
			set(other, add);
			held.add(other);
		}
	}

	private static void set(BlockPos pos, boolean add) {
		if (add) {
			blocks.add(pos);
		} else {
			blocks.remove(pos);
		}
	}
}
