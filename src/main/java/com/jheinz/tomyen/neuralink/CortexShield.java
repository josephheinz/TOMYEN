package com.jheinz.tomyen.neuralink;

import java.util.List;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;

/**
 * Hard-Light Aegis: channels a glowing frontal hex-barrier particle plane that deflects incoming projectiles
 * right back along the wearer's look vector (+12 Heat per reflection) and reduces frontal melee damage by 60%.
 */
public final class CortexShield implements NeuralCore.Ability {
	private static final double DEFLECT_RANGE = 3.2;
	private static final float REFLECT_HEAT = 12.0f;
	private static final float FRONTAL_MELEE_FACTOR = 0.40f;
	private static final DustParticleOptions AEGIS_BLUE = new DustParticleOptions(NeuralinkModule.CORTEX_SHIELD.color(), 0.95f);
	private static final DustParticleOptions AEGIS_CORE = new DustParticleOptions(0xCFE8FF, 0.7f);

	@Override
	public boolean start(ServerPlayer player, NeuralCore.State state) {
		player.level().playSound(null, player.getX(), player.getEyeY(), player.getZ(),
				SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.7f, 1.65f);
		player.level().playSound(null, player.getX(), player.getEyeY(), player.getZ(),
				SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.8f, 1.35f);
		return true;
	}

	@Override
	public boolean channel(ServerPlayer player, NeuralCore.State state) {
		ServerLevel level = (ServerLevel) player.level();
		Vec3 eye = player.getEyePosition();
		Vec3 look = player.getViewVector(1.0f).normalize();
		Vec3 center = player.position().add(0.0, player.getBbHeight() * 0.55, 0.0);

		// Draw glowing frontal hex-barrier particle plane every 2 ticks
		if (player.tickCount % 2 == 0) {
			renderHexPlane(level, eye, look);
		}

		// Deflect incoming projectiles within ~3.2m in front of the player's view cone
		List<Projectile> incoming = level.getEntitiesOfClass(Projectile.class,
				player.getBoundingBox().inflate(DEFLECT_RANGE + 0.6),
				proj -> proj.isAlive() && !proj.isRemoved() && proj.getOwner() != player);
		for (Projectile proj : incoming) {
			Vec3 toProj = proj.position().subtract(center);
			double dist = toProj.length();
			if (dist > DEFLECT_RANGE + 0.4 || dist < 1.0e-4) {
				continue;
			}
			// Must be in front of the player's view cone and travelling toward them
			if (toProj.scale(1.0 / dist).dot(look) < 0.25) {
				continue;
			}
			Vec3 vel = proj.getDeltaMovement();
			if (vel.lengthSqr() < 0.01) {
				continue;
			}
			if (vel.dot(center.subtract(proj.position())) <= 0.0) {
				continue;
			}

			double reflectSpeed = Math.max(1.45, vel.length() * 1.15);
			proj.setOwner(player);
			proj.setDeltaMovement(look.scale(reflectSpeed));
			proj.needsSync = true;

			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, proj.getX(), proj.getY(), proj.getZ(), 14, 0.2, 0.2, 0.2, 0.28);
			level.sendParticles(AEGIS_CORE, proj.getX(), proj.getY(), proj.getZ(), 8, 0.22, 0.22, 0.22, 0.02);
			level.playSound(null, proj.getX(), proj.getY(), proj.getZ(),
					SoundEvents.ANVIL_PLACE, SoundSource.PLAYERS, 0.45f, 1.95f);
			level.playSound(null, proj.getX(), proj.getY(), proj.getZ(),
					SoundEvents.SHIELD_BLOCK.value(), SoundSource.PLAYERS, 0.85f, 1.6f);

			NeuralCore.addHeat(player, state, REFLECT_HEAT);
			if (state.overheated) {
				return false;
			}
		}

		return true;
	}

	@Override
	public void stop(ServerPlayer player, NeuralCore.State state, boolean interrupted) {
		if (state.overheated) {
			state.cooldowns[NeuralinkModule.CORTEX_SHIELD.ordinal()] = NeuralinkModule.CORTEX_SHIELD.cooldownTicks();
		}
		player.level().playSound(null, player.getX(), player.getEyeY(), player.getZ(),
				SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 0.55f, 1.5f);
	}

	/** Called from {@link com.jheinz.tomyen.mixin.LivingEntityNeuralinkMixin}: reduces frontal melee damage by 60%. */
	public static float modifyIncomingDamage(LivingEntity victim, ServerLevel level, DamageSource source, float damage) {
		if (damage <= 0.0f || !(victim instanceof ServerPlayer defender)) {
			return damage;
		}
		if (NeuralCore.channelling(defender) != NeuralinkModule.CORTEX_SHIELD) {
			return damage;
		}
		Entity direct = source.getDirectEntity();
		if (direct == null || direct instanceof Projectile) {
			return damage;
		}
		Vec3 toAttacker = direct.position().subtract(defender.position());
		if (toAttacker.lengthSqr() < 1.0e-4) {
			return damage;
		}
		Vec3 look = defender.getViewVector(1.0f);
		Vec3 horizLook = new Vec3(look.x, 0.0, look.z);
		Vec3 horizTo = new Vec3(toAttacker.x, 0.0, toAttacker.z);
		if (horizLook.lengthSqr() < 1.0e-4 || horizTo.lengthSqr() < 1.0e-4) {
			return damage;
		}
		if (horizTo.normalize().dot(horizLook.normalize()) < 0.15) {
			return damage;
		}

		Vec3 impact = defender.getEyePosition().add(look.scale(1.35)).add(0.0, -0.25, 0.0);
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, impact.x, impact.y, impact.z, 12, 0.35, 0.35, 0.35, 0.2);
		level.sendParticles(AEGIS_BLUE, impact.x, impact.y, impact.z, 10, 0.35, 0.35, 0.35, 0.02);
		level.playSound(null, defender.getX(), defender.getY(), defender.getZ(),
				SoundEvents.SHIELD_BLOCK.value(), SoundSource.PLAYERS, 0.9f, 1.35f);
		return damage * FRONTAL_MELEE_FACTOR;
	}

	private static void renderHexPlane(ServerLevel level, Vec3 eye, Vec3 look) {
		Vec3 right = look.cross(new Vec3(0.0, 1.0, 0.0));
		if (right.lengthSqr() < 1.0e-4) {
			right = new Vec3(1.0, 0.0, 0.0);
		} else {
			right = right.normalize();
		}
		Vec3 up = right.cross(look).normalize();
		Vec3 planeCenter = eye.add(look.scale(1.7)).add(up.scale(-0.22));
		double radius = 1.05;

		Vec3[] verts = new Vec3[6];
		for (int i = 0; i < 6; i++) {
			double angle = (Math.PI / 3.0) * i + Math.PI / 6.0;
			verts[i] = planeCenter.add(right.scale(Math.cos(angle) * radius)).add(up.scale(Math.sin(angle) * radius));
		}
		for (int i = 0; i < 6; i++) {
			Vec3 a = verts[i];
			Vec3 b = verts[(i + 1) % 6];
			level.sendParticles(AEGIS_BLUE, a.x, a.y, a.z, 1, 0.0, 0.0, 0.0, 0.0);
			Vec3 mid = a.lerp(b, 0.5);
			level.sendParticles(AEGIS_CORE, mid.x, mid.y, mid.z, 1, 0.0, 0.0, 0.0, 0.0);
		}
		level.sendParticles(AEGIS_CORE, planeCenter.x, planeCenter.y, planeCenter.z, 1, 0.08, 0.08, 0.08, 0.0);
	}
}
