package com.jheinz.tomyen.fusion.ranged;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.fishgun.FishGuns;
import com.jheinz.tomyen.fusion.FusionTooltipItem;
import com.jheinz.tomyen.shotgun.Shotguns;

/**
 * Chum Cannon (Fish Gun + Remington 870): pump-action fish-spread shotgun that blasts 6 slippery chum-fish pellets in
 * a wide cone with juicy pump clacks, wet splash particles, knockback, chum slowness, and occasional crit fish slaps!
 */
public class ChumCannonItem extends Item {
	private static final int PELLETS = 6;
	private static final int COOLDOWN_TICKS = 14;
	private static final double PELLET_SPEED = 1.95;
	private static final double SPREAD_CONE = 0.145;
	private static final DustParticleOptions CHUM_SPRAY = new DustParticleOptions(0x52A89C, 1.05f);

	private record PendingPump(UUID playerId, long triggerTick, boolean forward) {
	}

	private static final List<PendingPump> PUMPS = new ArrayList<>();

	public ChumCannonItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (level instanceof ServerLevel serverLevel) {
			Vec3 muzzle = RangedFusions.muzzlePos(player);
			Vec3 look = player.getViewVector(1.0f);
			Vec3 right = new Vec3(-look.z, 0.0, look.x);
			right = right.lengthSqr() < 1.0e-6 ? new Vec3(1.0, 0.0, 0.0) : right.normalize();
			Vec3 up = right.cross(look).normalize();
			RandomSource rng = player.getRandom();

			// Midair jump-shot or lucky 22% roll empowers the blast with a wet crit slap!
			boolean critBlast = !player.onGround() || rng.nextFloat() < 0.22f;

			for (int i = 0; i < PELLETS; i++) {
				// Ring + center spread pattern for reliable chunky shotgun hits
				double angle = (i == 0 ? rng.nextDouble() : (i - 1) / (double) (PELLETS - 1)) * Math.PI * 2.0
						+ (rng.nextDouble() - 0.5) * 0.45;
				double radius = i == 0 ? rng.nextDouble() * 0.035 : (0.065 + rng.nextDouble() * (SPREAD_CONE - 0.05));
				Vec3 dir = look.add(right.scale(Math.cos(angle) * radius))
						.add(up.scale(Math.sin(angle) * radius))
						.normalize();
				double spd = PELLET_SPEED * (0.92 + rng.nextDouble() * 0.16);
				ChumPelletProjectile pellet = new ChumPelletProjectile(serverLevel, player, muzzle, critBlast && i < 2);
				pellet.launch(dir.scale(spd));
				serverLevel.addFreshEntity(pellet);
			}

			// Layered Remington blast + pneumatic Fish Gun thump + scheduled pump clack!
			serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
					Shotguns.REMINGTON_870_SHOT, SoundSource.PLAYERS, 0.95f, 0.92f + rng.nextFloat() * 0.12f);
			serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
					FishGuns.FISH_GUN_FIRE, SoundSource.PLAYERS, 0.85f, 1.05f + rng.nextFloat() * 0.15f);

			long now = serverLevel.getGameTime();
			PUMPS.add(new PendingPump(player.getUUID(), now + 5L, false));
			PUMPS.add(new PendingPump(player.getUUID(), now + 9L, true));

			// Juicy wet muzzle burst
			serverLevel.sendParticles(ParticleTypes.SPLASH, muzzle.x, muzzle.y, muzzle.z, 18, 0.18, 0.18, 0.18, 0.18);
			serverLevel.sendParticles(ParticleTypes.POOF, muzzle.x, muzzle.y, muzzle.z, 7, 0.12, 0.12, 0.12, 0.05);
			serverLevel.sendParticles(CHUM_SPRAY, muzzle.x, muzzle.y, muzzle.z, 10, 0.22, 0.18, 0.22, 0.04);

			// Crisp recoil shove
			Vec3 kick = look.scale(-0.22);
			player.push(kick.x, Math.max(0.0, kick.y * 0.5), kick.z);
			player.needsSync = true;

			player.awardStat(Stats.ITEM_USED.get(this));
			if (!player.hasInfiniteMaterials()) {
				stack.hurtAndBreak(1, player, hand);
			}
		}
		player.getCooldowns().addCooldown(stack, COOLDOWN_TICKS);
		return InteractionResult.SUCCESS;
	}

	/** Plays the crisp Remington pump-back and pump-forward clacks a few ticks after each blast. */
	public static void tick(ServerLevel level) {
		if (PUMPS.isEmpty()) {
			return;
		}
		long now = level.getGameTime();
		for (Iterator<PendingPump> it = PUMPS.iterator(); it.hasNext(); ) {
			PendingPump p = it.next();
			if (now < p.triggerTick) {
				continue;
			}
			Player player = level.getPlayerByUUID(p.playerId);
			if (player != null) {
				level.playSound(null, player.getX(), player.getY(), player.getZ(),
						p.forward ? Shotguns.PUMP_FORWARD : Shotguns.PUMP_BACK,
						SoundSource.PLAYERS, 0.72f, p.forward ? 1.05f : 0.96f);
			}
			it.remove();
		}
	}

	public static void clear() {
		PUMPS.clear();
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip,
			TooltipFlag flag) {
		FusionTooltipItem.appendFusionLines(tooltip,
				"item.tomyen.chum_cannon.spread",
				"item.tomyen.chum_cannon.chum");
	}
}
