package com.jheinz.tomyen.arsenal.heavy;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.drill.Drills;
import com.jheinz.tomyen.util.SkyblockTooltip;

/**
 * Tectonic Saw-Axe (Tungsten Carbide + Oil): heavy industrial chainsaw-greataxe.
 * <ul>
 * <li><b>Left-Click:</b> Brutal heavy carbide axe cleaves; mines wood and stone blocks cleanly.
 * <li><b>Hold Right-Click:</b> Continuously revs the spinning tungsten-carbide sawblade with roaring mechanical revving
 * audio and hot spark showers — shredding mobs in front of you at high tick-rate AND rapidly chewing straight through
 * wood and stone blocks!
 * </ul>
 */
public class TectonicSawAxeItem extends Item implements SkyblockTooltip.SkyblockItem {
	@Override
	public String skyblockCategory() {
		return "GREATAXE";
	}
	public static final double SAW_REACH_MOBS = 3.2;
	public static final double SAW_REACH_BLOCKS = 4.5;
	public static final float SHRED_DAMAGE_PER_PULSE = 3.2f;
	public static final int SHRED_INTERVAL_TICKS = 3;
	private static final int SPARK_AMBER = 0xFFAA22;

	private static final Map<UUID, ChewState> CHEWING = new HashMap<>();

	public TectonicSawAxeItem(Properties properties) {
		super(properties);
	}

	private static final class ChewState {
		final ServerLevel level;
		BlockPos pos;
		float progress;
		int lastTick;

		ChewState(ServerLevel level, BlockPos pos, int lastTick) {
			this.level = level;
			this.pos = pos;
			this.lastTick = lastTick;
		}
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND) {
			return InteractionResult.PASS;
		}
		player.startUsingItem(hand);
		if (level instanceof ServerLevel server) {
			server.playSound(null, player.getX(), player.getY(), player.getZ(),
					SoundEvents.GRINDSTONE_USE, SoundSource.PLAYERS, 0.85f, 1.35f);
		}
		return InteractionResult.CONSUME;
	}

	@Override
	public int getUseDuration(ItemStack stack, LivingEntity user) {
		return 72000;
	}

	@Override
	public ItemUseAnimation getUseAnimation(ItemStack stack) {
		return ItemUseAnimation.BLOCK;
	}

	@Override
	public void onUseTick(Level level, LivingEntity user, ItemStack stack, int ticksRemaining) {
		if (!(level instanceof ServerLevel server) || !(user instanceof ServerPlayer player)) {
			return;
		}
		int ticks = getUseDuration(stack, user) - ticksRemaining;
		Vec3 eye = player.getEyePosition();
		Vec3 look = player.getLookAngle().normalize();
		Vec3 bladeTip = eye.add(look.scale(1.85)).add(0.0, -0.2, 0.0);

		// Loud industrial chainsaw revving sound & hot amber/spark spray
		if (ticks % 4 == 0) {
			float pitch = 1.45f + (ticks % 12) * 0.025f;
			server.playSound(null, player.getX(), player.getY(), player.getZ(),
					SoundEvents.GRINDSTONE_USE, SoundSource.PLAYERS, 0.72f, pitch);
		}
		if (ticks % 8 == 0) {
			server.playSound(null, player.getX(), player.getY(), player.getZ(),
					Drills.DRILL_MOTOR, SoundSource.PLAYERS, 0.55f, 0.82f);
		}
		if (ticks % 2 == 0) {
			DustParticleOptions spark = new DustParticleOptions(SPARK_AMBER, 0.9f);
			server.sendParticles(spark, bladeTip.x, bladeTip.y, bladeTip.z, 2, 0.2, 0.2, 0.2, 0.0);
			server.sendParticles(ParticleTypes.SMOKE, bladeTip.x, bladeTip.y + 0.15, bladeTip.z, 1, 0.12, 0.12, 0.12, 0.02);
		}

		// 1. High tick-rate mob shredding directly in front of the spinning blade!
		if (ticks % SHRED_INTERVAL_TICKS == 0) {
			shredMobs(server, player, stack, eye, look, ticks);
		}

		// 2. Rapidly chew through wood & stone blocks in front of the sawblade!
		chewBlocks(server, player, stack, eye, look, ticks);
	}

	private static void shredMobs(ServerLevel level, ServerPlayer player, ItemStack stack, Vec3 eye, Vec3 look, int ticks) {
		AABB shredBox = player.getBoundingBox().expandTowards(look.scale(SAW_REACH_MOBS)).inflate(0.85, 0.5, 0.85);
		DamageSource source = level.damageSources().playerAttack(player);
		int shredded = 0;

		for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, shredBox, e -> HeavyWeapons.canHit(player, e))) {
			Vec3 toTarget = target.getEyePosition().subtract(eye);
			double along = toTarget.dot(look);
			if (along < 0.0 || along > SAW_REACH_MOBS + target.getBbWidth() * 0.5) {
				continue;
			}
			Vec3 closest = eye.add(look.scale(Math.min(SAW_REACH_MOBS, along)));
			if (target.getBoundingBox().inflate(0.65).distanceToSqr(closest) > 1.25 * 1.25) {
				continue;
			}
			// High tick-rate shred bypasses standard i-frame stall
			target.damageCooldownTime = 0;
			if (target.hurtServer(level, source, SHRED_DAMAGE_PER_PULSE)) {
				// Subtle grinding tug/push to keep target rattling on the saw teeth
				target.push(look.x * 0.12, 0.04, look.z * 0.12);
				target.syncVelocity = true;
				level.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY(0.55), target.getZ(), 6, 0.25, 0.25, 0.25, 0.18);
				level.sendParticles(Drills.DRILL_SPARK, target.getX(), target.getY(0.55), target.getZ(), 4, 0.2, 0.2, 0.2, 0.12);
				shredded++;
			}
		}

		if (shredded > 0) {
			level.playSound(null, player.getX(), player.getY(), player.getZ(),
					SoundEvents.IRON_GOLEM_DAMAGE, SoundSource.PLAYERS, 0.5f, 1.65f);
			if (ticks % 9 == 0) {
				stack.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
			}
		}
	}

	private static void chewBlocks(ServerLevel level, ServerPlayer player, ItemStack stack, Vec3 eye, Vec3 look, int ticks) {
		Vec3 end = eye.add(look.scale(SAW_REACH_BLOCKS));
		BlockHitResult hit = level.clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
		if (hit.getType() != HitResult.Type.BLOCK) {
			clearChew(level, player);
			return;
		}

		BlockPos pos = hit.getBlockPos();
		BlockState state = level.getBlockState(pos);
		if (!isChewable(level, player, pos, state)) {
			clearChew(level, player);
			return;
		}

		ChewState chew = CHEWING.get(player.getUUID());
		if (chew == null || !chew.pos.equals(pos) || chew.level != level) {
			if (chew != null) {
				chew.level.destroyBlockProgress(player.getId(), chew.pos, -1);
			}
			chew = new ChewState(level, pos, ticks);
			CHEWING.put(player.getUUID(), chew);
		}
		chew.lastTick = (int) level.getGameTime();

		float hardness = Math.max(0.25f, state.getDestroySpeed(level, pos));
		boolean isWood = state.is(BlockTags.MINEABLE_WITH_AXE) || state.is(BlockTags.LOGS) || state.is(BlockTags.PLANKS);
		// Wood chews in ~2-3 ticks; stone/deepslate in ~5-8 ticks!
		float step = (isWood ? 0.55f : 0.34f) / Math.max(0.6f, hardness * 0.45f);
		chew.progress += step;

		Vec3 hitLoc = hit.getLocation();
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), hitLoc.x, hitLoc.y, hitLoc.z, 5, 0.18, 0.18, 0.18, 0.14);
		level.sendParticles(Drills.DRILL_SPARK, hitLoc.x, hitLoc.y, hitLoc.z, 3, 0.15, 0.15, 0.15, 0.1);
		if (ticks % 2 == 0) {
			level.playSound(null, pos, state.getSoundType().getHitSound(), SoundSource.BLOCKS, 0.65f, 1.3f);
		}

		if (chew.progress >= 1.0f) {
			level.destroyBlockProgress(player.getId(), pos, -1);
			CHEWING.remove(player.getUUID());
			player.gameMode.destroyBlock(pos);
		} else {
			int stage = Math.min(9, (int) (chew.progress * 10.0f));
			level.destroyBlockProgress(player.getId(), pos, stage);
		}
	}

	private static boolean isChewable(ServerLevel level, ServerPlayer player, BlockPos pos, BlockState state) {
		if (state.isAir() || !player.mayInteract(level, pos)) {
			return false;
		}
		float speed = state.getDestroySpeed(level, pos);
		if (speed < 0.0f || speed > 8.0f) {
			return false;
		}
		// Never chew block entities (chests, furnaces, machines) accidentally!
		if (state.hasBlockEntity()) {
			return false;
		}
		return state.is(BlockTags.MINEABLE_WITH_AXE)
				|| state.is(BlockTags.MINEABLE_WITH_PICKAXE)
				|| state.is(BlockTags.LOGS)
				|| state.is(BlockTags.PLANKS)
				|| state.is(BlockTags.BASE_STONE_OVERWORLD)
				|| state.is(BlockTags.BASE_STONE_NETHER);
	}

	private static void clearChew(ServerLevel level, ServerPlayer player) {
		ChewState old = CHEWING.remove(player.getUUID());
		if (old != null) {
			old.level.destroyBlockProgress(player.getId(), old.pos, -1);
		}
	}

	@Override
	public boolean releaseUsing(ItemStack stack, Level level, LivingEntity user, int remainingTime) {
		if (level instanceof ServerLevel server && user instanceof ServerPlayer sp) {
			clearChew(server, sp);
		}
		return true;
	}

	static void tick(ServerLevel level) {
		long now = level.getGameTime();
		Iterator<Map.Entry<UUID, ChewState>> it = CHEWING.entrySet().iterator();
		while (it.hasNext()) {
			Map.Entry<UUID, ChewState> entry = it.next();
			ChewState chew = entry.getValue();
			if (chew.level != level) {
				continue;
			}
			ServerPlayer player = level.getServer().getPlayerList().getPlayer(entry.getKey());
			if (player == null || !player.isUsingItem() || now - chew.lastTick > 2) {
				if (player != null) {
					level.destroyBlockProgress(player.getId(), chew.pos, -1);
				}
				it.remove();
			}
		}
	}

	static void clear() {
		CHEWING.clear();
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
		SkyblockTooltip.ability(tooltip, "Carbide Ripper", "HOLD RIGHT CLICK");
		SkyblockTooltip.line(tooltip, "Rev the spinning sawblade to shred foes for ",
				SkyblockTooltip.hl("3.2", ChatFormatting.RED), " dmg/pulse and chew straight through wood & stone.");
	}
}
