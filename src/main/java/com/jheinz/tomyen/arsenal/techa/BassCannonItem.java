package com.jheinz.tomyen.arsenal.techa;

import java.util.function.Consumer;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.trombone.Trombones;
import com.jheinz.tomyen.util.SkyblockTooltip;

/**
 * Bass Cannon (Upgraded Brass Trombone): oversized gleaming brass resonance horn. Right-Click unleashes a booming
 * concussive sonic shockwave cone that reflects incoming arrows, fireballs, and projectiles back at their attackers,
 * blasts enemies flying backward, and deals resonant AoE damage.
 */
public class BassCannonItem extends Item implements SkyblockTooltip.SkyblockItem {
	@Override
	public String skyblockCategory() {
		return "CANNON";
	}
	private static final int COOLDOWN_TICKS = 26;
	private static final double CONE_RANGE = 14.0;
	private static final double CONE_COS = Math.cos(Math.toRadians(38.0));
	private static final float MAX_DAMAGE = 9.5f;
	private static final float MIN_DAMAGE = 5.0f;
	private static final DustParticleOptions SONIC_GOLD = new DustParticleOptions(0xF2D479, 1.3f);
	private static final DustParticleOptions SONIC_CYAN = new DustParticleOptions(0x52E4FF, 1.25f);

	public BassCannonItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (player.getCooldowns().isOnCooldown(stack)) {
			return InteractionResult.PASS;
		}
		if (level instanceof ServerLevel server) {
			unleashBassDrop(server, player, stack, hand);
		}
		player.getCooldowns().addCooldown(stack, COOLDOWN_TICKS);
		return InteractionResult.SUCCESS;
	}

	private void unleashBassDrop(ServerLevel level, Player player, ItemStack stack, InteractionHand hand) {
		Vec3 eye = player.getEyePosition();
		Vec3 muzzle = TechWeaponsA.muzzlePos(player);
		Vec3 look = player.getViewVector(1.0f).normalize();
		Vec3 right = new Vec3(-look.z, 0.0, look.x);
		right = right.lengthSqr() < 1.0e-5 ? new Vec3(1.0, 0.0, 0.0) : right.normalize();
		Vec3 up = right.cross(look).normalize();

		AABB coneBox = new AABB(eye, eye.add(look.scale(CONE_RANGE))).inflate(CONE_RANGE * 0.55);

		// 1. Reflect incoming arrows, fireballs, wither skulls, wind charges & projectiles back at attackers!
		int reflected = 0;
		for (Projectile proj : level.getEntitiesOfClass(Projectile.class, coneBox, p -> p.isAlive() && !p.isRemoved())) {
			Vec3 toProj = proj.position().subtract(eye);
			double dist = toProj.length();
			if (dist > CONE_RANGE || (dist > 1.2 && toProj.scale(1.0 / dist).dot(look) < CONE_COS)) {
				continue;
			}
			// Skip projectiles already flying outward owned by this player just fired
			if (player.equals(proj.getOwner()) && proj.getDeltaMovement().dot(look) > 0.4) {
				continue;
			}
			Vec3 returnDir = look;
			Entity prevOwner = proj.getOwner();
			if (prevOwner != null && prevOwner != player && prevOwner.isAlive()
					&& prevOwner.distanceToSqr(proj) <= 44.0 * 44.0) {
				returnDir = prevOwner.getBoundingBox().getCenter().subtract(proj.position()).normalize();
			}
			double newSpeed = Math.max(1.85, proj.getDeltaMovement().length() * 1.65);
			proj.setOwner(player);
			proj.setDeltaMovement(returnDir.scale(newSpeed));
			proj.needsSync = true;
			reflected++;

			level.sendParticles(SONIC_CYAN, proj.getX(), proj.getY(), proj.getZ(), 8, 0.15, 0.15, 0.15, 0.06);
		}
		if (reflected > 0) {
			level.playSound(null, muzzle.x, muzzle.y, muzzle.z,
					SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.PLAYERS, 1.15f, 1.4f);
			level.playSound(null, muzzle.x, muzzle.y, muzzle.z,
					SoundEvents.SHIELD_BLOCK.value(), SoundSource.PLAYERS, 1.0f, 1.2f);
		}

		// 2. Blast enemies flying backward with resonant AoE sonic damage!
		DamageSource src = level.damageSources().sonicBoom(player);
		for (LivingEntity mob : level.getEntitiesOfClass(LivingEntity.class, coneBox, e -> TechWeaponsA.canDamage(player, e))) {
			Vec3 center = mob.getBoundingBox().getCenter();
			Vec3 toMob = center.subtract(eye);
			double dist = toMob.length();
			if (dist > CONE_RANGE) {
				continue;
			}
			double dot = dist < 1.2 ? 1.0 : toMob.scale(1.0 / dist).dot(look);
			if (dot < CONE_COS) {
				continue;
			}
			float factor = (float) Mth.clamp(1.0 - (dist / CONE_RANGE) * 0.65, 0.35, 1.0);
			float dmg = Mth.lerp(factor, MIN_DAMAGE, MAX_DAMAGE);
			mob.hurtServer(level, src, dmg);
			mob.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 35, 1), player);

			Vec3 pushDir = dist > 0.5 ? toMob.scale(1.0 / dist) : look;
			double resist = mob.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
			// Bass drop partially punches through knockback resistance!
			double kb = (1.15 + 1.1 * factor) * (1.0 - resist * 0.55);
			mob.push(pushDir.x * kb, 0.35 + 0.35 * factor, pushDir.z * kb);
			mob.needsSync = true;
		}

		// Subtle crisp bass recoil push on the player (allows a small bass-hop when aimed downward!)
		Vec3 selfKick = look.scale(-0.42);
		player.push(selfKick.x, Math.max(0.0, selfKick.y * 0.85), selfKick.z);
		player.needsSync = true;

		// 3. Expanding cyan-gold sonic shockwave rings marching down the cone!
		int rings = 6;
		for (int r = 1; r <= rings; r++) {
			double d = r * (CONE_RANGE / (rings + 0.5));
			double radius = 0.45 + r * 0.52;
			Vec3 ringCenter = muzzle.add(look.scale(d));
			if (r % 2 == 1) {
				level.sendParticles(ParticleTypes.SONIC_BOOM, ringCenter.x, ringCenter.y, ringCenter.z, 1, 0.0, 0.0, 0.0, 0.0);
			}
			DustParticleOptions dust = (r % 2 == 0) ? SONIC_CYAN : SONIC_GOLD;
			int pts = 10 + r * 4;
			for (int i = 0; i < pts; i++) {
				double ang = 2.0 * Math.PI * i / pts;
				Vec3 pt = ringCenter.add(right.scale(Math.cos(ang) * radius)).add(up.scale(Math.sin(ang) * radius));
				level.sendParticles(dust, pt.x, pt.y, pt.z, 1, 0.02, 0.02, 0.02, 0.0);
			}
		}
		for (int n = 0; n < 6; n++) {
			Vec3 np = muzzle.add(look.scale(1.5 + n * 1.4));
			level.sendParticles(ParticleTypes.NOTE, np.x, np.y + 0.2, np.z, 0, (n * 4) / 24.0, 0.0, 0.0, 1.0);
		}

		// Deep booming brass + sonic shockwave audio!
		level.playSound(null, player.getX(), player.getY(), player.getZ(), Trombones.ATTACK, SoundSource.PLAYERS, 1.45f, 0.52f);
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 0.72f, 0.78f);
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, 0.9f, 0.58f);

		EquipmentSlot slot = hand == InteractionHand.OFF_HAND ? EquipmentSlot.OFFHAND : EquipmentSlot.MAINHAND;
		stack.hurtAndBreak(1, player, slot);
		player.awardStat(Stats.ITEM_USED.get(this));
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip,
			TooltipFlag flag) {
		SkyblockTooltip.ability(tooltip, "Sonic Blast", "RIGHT CLICK");
		SkyblockTooltip.line(tooltip, "Unleash a ", SkyblockTooltip.hl("14m", ChatFormatting.GREEN),
				" shockwave cone (up to ", SkyblockTooltip.hl("9.5", ChatFormatting.RED),
				" dmg) that blasts foes back and ", SkyblockTooltip.hl("reflects projectiles", ChatFormatting.AQUA), "!");
		SkyblockTooltip.cooldown(tooltip, "1.3s");
	}
}
