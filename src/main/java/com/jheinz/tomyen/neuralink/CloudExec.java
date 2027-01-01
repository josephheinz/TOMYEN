package com.jheinz.tomyen.neuralink;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.Ammo;
import com.jheinz.tomyen.GunItem;
import com.jheinz.tomyen.MagazineItem;
import com.jheinz.tomyen.banana.Bananas;
import com.jheinz.tomyen.banana.ThrownBananaPeel;
import com.jheinz.tomyen.datacenter.ClusterRegistry;
import com.jheinz.tomyen.datacenter.ClusterStats;
import com.jheinz.tomyen.datacenter.ClusterTerminalBlockEntity;
import com.jheinz.tomyen.datacenter.DataCenters;
import com.jheinz.tomyen.datacenter.StorageCoreBlockEntity;
import com.jheinz.tomyen.datacenter.TechTreeState;
import com.jheinz.tomyen.energy.EnergyWeapons;
import com.jheinz.tomyen.energy.LaserRifleItem;
import com.jheinz.tomyen.launcher.Launchers;
import com.jheinz.tomyen.launcher.RocketLauncherItem;

/**
 * Cloud Uplink Strike: connects to the player's linked/nearest Data Center {@link ClusterTerminalBlockEntity}.
 * <ul>
 *   <li><b>Nominal Cluster:</b> calls an orbital compute strike at the aimed point (up to 48m) dealing
 *       {@code 10 + aiTier * 4} AoE damage in radius {@code 3.5 + aiTier * 0.5}, and pulls matching ammo/magazine
 *       refill from any linked online {@link StorageCoreBlockEntity} if holding a {@link GunItem}.</li>
 *   <li><b>Overheating / Hallucinating Cluster:</b> misfires and showers Magic Smoke, Banana Peels, and AI Slop!</li>
 *   <li><b>No Cluster Online:</b> warns the player to build/power a Data Center Cluster and refunds half the heat.</li>
 * </ul>
 */
public final class CloudExec implements NeuralCore.Ability {
	public static final double RANGE = 48.0;
	private static final DustParticleOptions GOLD_DUST = new DustParticleOptions(NeuralinkModule.CLOUD_EXEC.color(), 1.4f);
	private static final DustParticleOptions HALLUCINATION_SMOKE = new DustParticleOptions(0xC23BFF, 1.5f);

	@Override
	public boolean start(ServerPlayer player, NeuralCore.State state) {
		ServerLevel level = (ServerLevel) player.level();
		ClusterTerminalBlockEntity cluster = ClusterRegistry.forPlayer(player);

		if (cluster == null || !cluster.stats().isOnline()) {
			player.sendOverlayMessage(Component.translatable("neuralink.tomyen.cloud_exec.no_cluster")
					.withStyle(ChatFormatting.GOLD));
			level.playSound(null, player.getX(), player.getEyeY(), player.getZ(),
					SoundEvents.DISPENSER_FAIL, SoundSource.PLAYERS, 0.7f, 0.75f);
			// Refund half heat (charge 20 instead of 40) with a brief 2s lockout instead of full 15s CD
			NeuralCore.addHeat(player, state, NeuralinkModule.CLOUD_EXEC.heat() * 0.5f);
			state.cooldowns[NeuralinkModule.CLOUD_EXEC.ordinal()] = 40;
			return false;
		}

		Vec3 impact = pickImpact(level, player);
		ClusterStats stats = cluster.stats();

		if (stats.isOverheating() || stats.isHallucinating()) {
			hallucinateMisfire(level, player, impact);
			return true;
		}

		int aiTier = Math.max(stats.modelTier(), TechTreeState.get(level).highestAiTier());
		float damage = 10.0f + aiTier * 4.0f;
		double radius = 3.5 + aiTier * 0.5;

		// Sky-to-ground orbital compute beam
		for (int dy = 0; dy <= 28; dy++) {
			double y = impact.y + dy * 1.0;
			level.sendParticles(ParticleTypes.END_ROD, impact.x, y, impact.z, 3, 0.22, 0.25, 0.22, 0.02);
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, impact.x, y, impact.z, 4, 0.35, 0.25, 0.35, 0.08);
			if (dy % 2 == 0) {
				level.sendParticles(GOLD_DUST, impact.x, y, impact.z, 3, 0.3, 0.2, 0.3, 0.0);
			}
		}
		// Ground shockwave ring
		int ringPoints = 28;
		for (int i = 0; i < ringPoints; i++) {
			double angle = (Math.PI * 2.0 * i) / ringPoints;
			double rx = impact.x + Math.cos(angle) * radius;
			double rz = impact.z + Math.sin(angle) * radius;
			level.sendParticles(GOLD_DUST, rx, impact.y + 0.2, rz, 2, 0.08, 0.12, 0.08, 0.0);
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, rx, impact.y + 0.3, rz, 1, 0.05, 0.1, 0.05, 0.15);
		}
		level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, impact.x, impact.y + 0.6, impact.z, 1, 0.0, 0.0, 0.0, 0.0);

		level.playSound(null, impact.x, impact.y, impact.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 1.3f, 1.15f);
		level.playSound(null, impact.x, impact.y, impact.z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 1.1f, 1.3f);
		level.playSound(null, player.getX(), player.getEyeY(), player.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.6f, 1.85f);

		AABB area = new AABB(impact, impact).inflate(radius, radius + 1.5, radius);
		List<LivingEntity> victims = level.getEntitiesOfClass(LivingEntity.class, area,
				e -> e != player && e.isAlive() && !e.isSpectator()
						&& !(e instanceof Mob mob && NeuralHijack.isFriendly(mob, player)));
		for (LivingEntity victim : victims) {
			if (victim.position().distanceToSqr(impact) <= (radius + 0.6) * (radius + 0.6)) {
				victim.hurtServer(level, level.damageSources().indirectMagic(player, player), damage);
				Vec3 push = victim.position().subtract(impact);
				if (push.lengthSqr() > 1.0e-4) {
					push = push.normalize().scale(0.55);
					victim.push(push.x, 0.35, push.z);
				}
			}
		}

		boolean resupplied = tryUpliftAmmo(player, cluster);
		if (resupplied) {
			level.playSound(null, player.getX(), player.getY(), player.getZ(),
					SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.55f, 1.75f);
			player.sendOverlayMessage(Component.translatable("neuralink.tomyen.cloud_exec.strike_resupply", aiTier)
					.withColor(NeuralinkModule.CLOUD_EXEC.color()));
		} else {
			player.sendOverlayMessage(Component.translatable("neuralink.tomyen.cloud_exec.strike", aiTier)
					.withColor(NeuralinkModule.CLOUD_EXEC.color()));
		}
		return true;
	}

	private static Vec3 pickImpact(ServerLevel level, ServerPlayer player) {
		Entity entity = NeuralTargets.lookedAt(player, RANGE, e -> e instanceof LivingEntity && e != player);
		if (entity != null) {
			return entity.position();
		}
		Vec3 eye = player.getEyePosition();
		Vec3 end = eye.add(player.getViewVector(1.0f).scale(RANGE));
		BlockHitResult hit = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
		if (hit.getType() == HitResult.Type.BLOCK) {
			return hit.getLocation();
		}
		return end;
	}

	private static void hallucinateMisfire(ServerLevel level, ServerPlayer player, Vec3 impact) {
		RandomSource rand = level.getRandom();
		// Purple Magic Smoke cloud + sizzling smoke
		level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, impact.x, impact.y + 0.6, impact.z, 26, 1.2, 0.8, 1.2, 0.04);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, impact.x, impact.y + 0.8, impact.z, 20, 1.0, 0.6, 1.0, 0.05);
		level.sendParticles(HALLUCINATION_SMOKE, impact.x, impact.y + 0.7, impact.z, 32, 1.3, 0.9, 1.3, 0.02);

		// Shower Banana Peels!
		for (int i = 0; i < 3; i++) {
			ThrownBananaPeel peel = new ThrownBananaPeel(level, impact.x, impact.y + 1.5, impact.z, new ItemStack(Bananas.BANANA_PEEL));
			peel.setOwner(player);
			peel.setDeltaMovement((rand.nextDouble() - 0.5) * 0.5, 0.25 + rand.nextDouble() * 0.2, (rand.nextDouble() - 0.5) * 0.5);
			level.addFreshEntity(peel);
		}

		// Drop AI Slop & Magic Smoke gag items!
		Item[] gagItems = {DataCenters.AI_SLOP_BOOK, DataCenters.SPAM_NEWSLETTER, DataCenters.MAGIC_SMOKE};
		for (Item gag : gagItems) {
			ItemEntity drop = new ItemEntity(level,
					impact.x + (rand.nextDouble() - 0.5) * 1.4,
					impact.y + 1.2,
					impact.z + (rand.nextDouble() - 0.5) * 1.4,
					new ItemStack(gag, 1));
			drop.setDeltaMovement((rand.nextDouble() - 0.5) * 0.35, 0.35, (rand.nextDouble() - 0.5) * 0.35);
			level.addFreshEntity(drop);
		}

		level.playSound(null, impact.x, impact.y, impact.z, SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 1.0f, 0.7f);
		level.playSound(null, impact.x, impact.y, impact.z, Bananas.BOOP, SoundSource.PLAYERS, 1.0f, 1.15f);
		level.playSound(null, player.getX(), player.getEyeY(), player.getZ(), SoundEvents.ENDERMAN_STARE, SoundSource.PLAYERS, 0.45f, 1.8f);
		player.sendOverlayMessage(Component.translatable("neuralink.tomyen.cloud_exec.hallucinate")
				.withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD));
	}

	/**
	 * If the player holds a {@link GunItem}, looks for an online {@link StorageCoreBlockEntity} near their cluster
	 * and pulls up to 1 matching magazine or ammo stack into their inventory.
	 */
	private static boolean tryUpliftAmmo(ServerPlayer player, ClusterTerminalBlockEntity cluster) {
		ItemStack held = player.getMainHandItem();
		if (!(held.getItem() instanceof GunItem gun)) {
			return false;
		}
		if (!(cluster.getLevel() instanceof ServerLevel clusterLevel)) {
			return false;
		}
		StorageCoreBlockEntity core = findOnlineStorageCore(clusterLevel, cluster.getBlockPos());
		if (core == null) {
			return false;
		}

		List<Container> containers = core.linkedContainers();
		if (containers.isEmpty()) {
			return false;
		}

		// 1. Prefer a loaded compatible MagazineItem for magazine-fed guns
		if (!gun.magazines().isEmpty()) {
			for (Container c : containers) {
				for (int i = 0; i < c.getContainerSize(); i++) {
					ItemStack s = c.getItem(i);
					if (!s.isEmpty() && s.getItem() instanceof MagazineItem mag
							&& gun.magazines().contains(mag) && MagazineItem.rounds(s) > 0) {
						ItemStack pulled = s.split(1);
						c.setChanged();
						DataCenters.giveOrDrop(player, pulled);
						return true;
					}
				}
			}
		}

		// 2. Otherwise pull up to 1 matching ammo stack (bullets, shells, slugs, uranium cells, rockets)
		for (Container c : containers) {
			for (int i = 0; i < c.getContainerSize(); i++) {
				ItemStack s = c.getItem(i);
				if (!s.isEmpty() && matchesGunAmmo(gun, s)) {
					ItemStack pulled = s.copy();
					c.setItem(i, ItemStack.EMPTY);
					c.setChanged();
					DataCenters.giveOrDrop(player, pulled);
					return true;
				}
			}
		}
		return false;
	}

	private static boolean matchesGunAmmo(GunItem gun, ItemStack stack) {
		if (gun instanceof LaserRifleItem) {
			return stack.is(EnergyWeapons.URANIUM_POWER_CELL);
		}
		if (gun instanceof RocketLauncherItem) {
			return Launchers.ROCKETS.contains(stack.getItem());
		}
		for (Ammo a : gun.ammo()) {
			if (stack.is(a.item())) {
				return true;
			}
		}
		return false;
	}

	private static StorageCoreBlockEntity findOnlineStorageCore(ServerLevel level, BlockPos center) {
		int radius = 40;
		int rSq = radius * radius;
		int minCx = (center.getX() - radius) >> 4;
		int maxCx = (center.getX() + radius) >> 4;
		int minCz = (center.getZ() - radius) >> 4;
		int maxCz = (center.getZ() + radius) >> 4;
		StorageCoreBlockEntity best = null;
		double bestDist = Double.MAX_VALUE;
		for (int cx = minCx; cx <= maxCx; cx++) {
			for (int cz = minCz; cz <= maxCz; cz++) {
				if (!level.hasChunk(cx, cz)) {
					continue;
				}
				LevelChunk chunk = level.getChunk(cx, cz);
				for (BlockEntity be : chunk.getBlockEntities().values()) {
					if (be instanceof StorageCoreBlockEntity core && core.isOnline() && !core.isHallucinating()) {
						double dSq = be.getBlockPos().distSqr(center);
						if (dSq <= rSq && dSq < bestDist) {
							bestDist = dSq;
							best = core;
						}
					}
				}
			}
		}
		return best;
	}
}
