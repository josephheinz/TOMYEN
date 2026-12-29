package com.jheinz.tomyen.client.casino;

import org.jspecify.annotations.Nullable;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import com.jheinz.tomyen.casino.AbstractCasinoTableBlock;
import com.jheinz.tomyen.casino.CasinoChipLayout;
import com.jheinz.tomyen.casino.CasinoTablePartBlock;
import com.jheinz.tomyen.casino.DiegeticTableBlockEntity;
import com.jheinz.tomyen.casino.TableCoords;

/**
 * Shared client-side raycast resolver: checks physical 3D rail chip stacks FIRST (even when rising above the
 * tabletop into air!), then falls back to exact continuous (u, v) tabletop surface hit-testing.
 */
public final class CasinoLookHelper {
	public record LookTarget(BlockPos masterPos, DiegeticTableBlockEntity table, double u, double v,
			DiegeticTableBlockEntity.HoverZone zone, int physicalDenom) {
	}

	private CasinoLookHelper() {
	}

	public static @Nullable LookTarget currentLookTarget() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null) return null;

		HitResult hit = mc.hitResult;
		double reach = mc.player.blockInteractionRange();
		double blockDist = (hit != null && hit.getType() == HitResult.Type.BLOCK)
				? hit.getLocation().distanceTo(mc.player.getEyePosition())
				: reach;

		// Priority 1: Exact 3D raycast against physical 3D chip stacks sitting on nearby tables!
		CasinoChipLayout.StackHit chipHit = CasinoChipLayout.raycastRailStacks(mc.player, mc.level, Math.min(reach, blockDist + 0.08));
		if (chipHit != null) {
			DiegeticTableBlockEntity.HoverZone zone = chipHit.table().buildPhysicalChipHover(
					chipHit.bounds(), mc.player.getMainHandItem(), mc.player.isShiftKeyDown());
			double cu = (chipHit.bounds().u0() + chipHit.bounds().u1()) * 0.5;
			double cv = (chipHit.bounds().v0() + chipHit.bounds().v1()) * 0.5;
			return new LookTarget(chipHit.masterPos(), chipHit.table(), cu, cv, zone, chipHit.bounds().denomIdx());
		}

		// Priority 2: Standard felt/table surface hit-testing
		if (!(hit instanceof BlockHitResult bhr) || hit.getType() != HitResult.Type.BLOCK) {
			return null;
		}
		BlockPos hitPos = bhr.getBlockPos();
		BlockState state = mc.level.getBlockState(hitPos);
		BlockPos masterPos;
		Direction facing;
		if (state.getBlock() instanceof AbstractCasinoTableBlock) {
			masterPos = hitPos;
			facing = state.getValue(AbstractCasinoTableBlock.FACING);
		} else if (state.getBlock() instanceof CasinoTablePartBlock) {
			masterPos = CasinoTablePartBlock.masterPos(hitPos, state);
			facing = state.getValue(CasinoTablePartBlock.FACING);
		} else {
			return null;
		}
		if (!(mc.level.getBlockEntity(masterPos) instanceof DiegeticTableBlockEntity table)) {
			return null;
		}
		double[] uv = TableCoords.worldToTable(masterPos, facing, bhr.getLocation());
		DiegeticTableBlockEntity.HoverZone zone = table.hoverAt(uv[0], uv[1], mc.player.getMainHandItem(), mc.player.isShiftKeyDown());
		if (zone == null) {
			return null;
		}
		return new LookTarget(masterPos, table, uv[0], uv[1], zone, -1);
	}
}
