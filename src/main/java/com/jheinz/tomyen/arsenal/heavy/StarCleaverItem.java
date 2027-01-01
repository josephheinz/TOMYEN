package com.jheinz.tomyen.arsenal.heavy;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.meteorite.StarSteel;
import com.jheinz.tomyen.util.SkyblockTooltip;

/**
 * Star-Cleaver (Star Steel): enormous cosmic split-blade greatsword with a glowing violet-gold gravity core.
 * <ul>
 * <li><b>Left-Click:</b> Massive cosmic strikes (+2 bonus damage at night) that build <b>Gravity Charge</b> (0..5,
 * stored on the item component and shown in the tooltip &amp; actionbar).
 * <li><b>Right-Click:</b> Consumes stored Gravity Charge to perform a <b>Leaping Gravity Cleave</b> — vaults forward,
 * pulls nearby mobs inward into a gravity well, and slams down with a starlight AoE scaling strongly with charge!
 * </ul>
 */
public class StarCleaverItem extends Item implements SkyblockTooltip.SkyblockItem {
	@Override
	public String skyblockCategory() {
		return "GREATSWORD";
	}
	public static final int MAX_GRAVITY_CHARGE = 5;
	public static final float NIGHT_BONUS_DAMAGE = 2.0f;
	public static final int CLEAVE_COOLDOWN = 46;
	private static final int COSMIC_VIOLET = 0xB84DFF;
	private static final int COSMIC_GOLD = 0xFFE066;

	private static final Map<UUID, GravityLeap> ACTIVE_LEAPS = new HashMap<>();

	public StarCleaverItem(Properties properties) {
		super(properties);
	}

	private static final class GravityLeap {
		final ServerLevel level;
		final int charges;
		final Vec3 dir;
		int ticks;

		GravityLeap(ServerLevel level, int charges, Vec3 dir) {
			this.level = level;
			this.charges = charges;
			this.dir = dir;
		}
	}

	public static int getCharge(ItemStack stack) {
		return Mth.clamp(stack.getOrDefault(HeavyWeapons.GRAVITY_CHARGE, 0), 0, MAX_GRAVITY_CHARGE);
	}

	public static void setCharge(ItemStack stack, int charge) {
		int clamped = Mth.clamp(charge, 0, MAX_GRAVITY_CHARGE);
		if (clamped <= 0) {
			stack.remove(HeavyWeapons.GRAVITY_CHARGE);
		} else {
			stack.set(HeavyWeapons.GRAVITY_CHARGE, clamped);
		}
	}

	@Override
	public float getAttackDamageBonus(Entity victim, float damage, DamageSource damageSource) {
		return victim.level().isDarkOutside() ? NIGHT_BONUS_DAMAGE : 0.0f;
	}

	@Override
	public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
		if (!(attacker.level() instanceof ServerLevel level)) {
			return;
		}
		int prev = getCharge(stack);
		int next = Math.min(MAX_GRAVITY_CHARGE, prev + 1);
		setCharge(stack, next);

		DustParticleOptions violet = new DustParticleOptions(COSMIC_VIOLET, 1.25f);
		level.sendParticles(violet, target.getX(), target.getY(0.6), target.getZ(), 10, 0.35, 0.35, 0.35, 0.0);
		level.sendParticles(ParticleTypes.END_ROD, target.getX(), target.getY(0.6), target.getZ(), 6, 0.3, 0.3, 0.3, 0.04);
		level.playSound(null, attacker.getX(), attacker.getY(), attacker.getZ(),
				SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.85f, 0.85f + next * 0.16f);

		if (attacker instanceof ServerPlayer sp) {
			String pips = "\u25C6".repeat(next) + "\u25C7".repeat(MAX_GRAVITY_CHARGE - next);
			ChatFormatting col = next >= MAX_GRAVITY_CHARGE ? ChatFormatting.GOLD : ChatFormatting.LIGHT_PURPLE;
			sp.sendOverlayMessage(Component.translatable("message.tomyen.star_cleaver.charge", pips, next, MAX_GRAVITY_CHARGE)
					.withStyle(col));
		}
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (hand != InteractionHand.MAIN_HAND || player.getCooldowns().isOnCooldown(stack) || player.isPassenger()) {
			return InteractionResult.PASS;
		}
		int charges = getCharge(stack);
		if (level instanceof ServerLevel server) {
			setCharge(stack, 0);
			Vec3 dir = HeavyWeapons.flatLook(player);
			ACTIVE_LEAPS.put(player.getUUID(), new GravityLeap(server, charges, dir));

			// Vault into the air while opening the cosmic gravity well!
			double forward = 0.68 + charges * 0.05;
			double lift = 0.56 + charges * 0.03;
			player.setDeltaMovement(dir.x * forward, lift, dir.z * forward);
			player.syncVelocity = true;
			player.resetFallDistance();

			server.playSound(null, player.getX(), player.getY(), player.getZ(),
					SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.9f, 1.35f);
			server.playSound(null, player.getX(), player.getY(), player.getZ(),
					SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0f, 0.9f + charges * 0.12f);

			stack.hurtAndBreak(2 + charges, player, EquipmentSlot.MAINHAND);
		}
		player.getCooldowns().addCooldown(stack, CLEAVE_COOLDOWN);
		if (!level.isClientSide()) {
			player.swing(InteractionHand.MAIN_HAND, stack.getAttackAnimation(), true);
		}
		return InteractionResult.SUCCESS;
	}

	static void tick(ServerLevel level) {
		Iterator<Map.Entry<UUID, GravityLeap>> it = ACTIVE_LEAPS.entrySet().iterator();
		while (it.hasNext()) {
			Map.Entry<UUID, GravityLeap> entry = it.next();
			GravityLeap leap = entry.getValue();
			if (leap.level != level) {
				continue;
			}
			ServerPlayer player = level.getServer().getPlayerList().getPlayer(entry.getKey());
			if (player == null || !player.isAlive() || player.level() != level) {
				it.remove();
				continue;
			}

			leap.ticks++;
			player.resetFallDistance();

			// Gravity Well pull phase: draw nearby mobs inward toward the landing focus ahead of the player!
			Vec3 wellCenter = player.position().add(leap.dir.scale(2.0));
			double pullRadius = 4.6 + leap.charges * 0.85;
			AABB pullBox = new AABB(wellCenter.x - pullRadius, wellCenter.y - 3.0, wellCenter.z - pullRadius,
					wellCenter.x + pullRadius, wellCenter.y + 3.5, wellCenter.z + pullRadius);
			for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, pullBox, e -> HeavyWeapons.canHit(player, e))) {
				Vec3 inward = wellCenter.subtract(target.position());
				double dist = inward.length();
				if (dist > 0.65 && dist <= pullRadius) {
					double strength = (0.20 + leap.charges * 0.045) * Mth.clamp(dist / pullRadius, 0.35, 1.0);
					Vec3 norm = inward.scale(1.0 / dist);
					target.push(norm.x * strength, 0.09, norm.z * strength);
					target.syncVelocity = true;
				}
			}

			// Swirling cosmic starlight trail around player during leap
			DustParticleOptions violet = new DustParticleOptions(COSMIC_VIOLET, 1.35f);
			DustParticleOptions gold = new DustParticleOptions(COSMIC_GOLD, 1.1f);
			double a = leap.ticks * 0.9;
			level.sendParticles(violet, player.getX() + Math.cos(a) * 1.1, player.getY() + 1.0, player.getZ() + Math.sin(a) * 1.1, 2, 0.1, 0.1, 0.1, 0.0);
			level.sendParticles(gold, wellCenter.x + Math.cos(-a) * 1.8, wellCenter.y + 0.4, wellCenter.z + Math.sin(-a) * 1.8, 2, 0.1, 0.1, 0.1, 0.0);
			level.sendParticles(ParticleTypes.PORTAL, wellCenter.x, wellCenter.y + 0.6, wellCenter.z, 6, 1.4, 0.5, 1.4, 0.15);

			// Slam down on landing (after at least 5 ticks) or force downward cleave at tick 11
			if (leap.ticks == 8 && !player.onGround()) {
				Vec3 v = player.getDeltaMovement();
				player.setDeltaMovement(v.x * 0.75, -0.85, v.z * 0.75);
				player.syncVelocity = true;
			}
			boolean landed = (leap.ticks >= 5 && player.onGround()) || leap.ticks >= 14;
			if (landed) {
				starlightSlam(level, player, leap);
				it.remove();
			}
		}
	}

	private static void starlightSlam(ServerLevel level, ServerPlayer player, GravityLeap leap) {
		Vec3 impact = player.position().add(leap.dir.scale(1.6));
		double radius = 4.2 + leap.charges * 0.65;
		float baseDamage = 10.5f + leap.charges * 2.8f + (StarSteel.isNight(player) ? 3.0f : 0.0f);

		AABB hitBox = new AABB(impact.x - radius, impact.y - 2.0, impact.z - radius,
				impact.x + radius, impact.y + 3.0, impact.z + radius);
		DamageSource source = level.damageSources().playerAttack(player);

		for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, hitBox, e -> HeavyWeapons.canHit(player, e))) {
			Vec3 away = new Vec3(target.getX() - impact.x, 0.0, target.getZ() - impact.z);
			double dist = away.length();
			if (dist > radius + target.getBbWidth() * 0.5) {
				continue;
			}
			float falloff = (float) (1.0 - 0.3 * Mth.clamp(dist / radius, 0.0, 1.0));
			if (target.hurtServer(level, source, baseDamage * falloff)) {
				target.addEffect(new MobEffectInstance(MobEffects.GLOWING, 80 + leap.charges * 20, 0), player);
				target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 50 + leap.charges * 10, 1), player);
				Vec3 dir = dist > 1.0e-3 ? away.scale(1.0 / dist) : leap.dir;
				target.push(dir.x * (0.4 + leap.charges * 0.12), 0.38 + leap.charges * 0.06, dir.z * (0.4 + leap.charges * 0.12));
				target.syncVelocity = true;
			}
		}

		// Cosmic Starlight Nova burst!
		DustParticleOptions violet = new DustParticleOptions(COSMIC_VIOLET, 1.6f);
		DustParticleOptions gold = new DustParticleOptions(COSMIC_GOLD, 1.35f);
		for (double r = 1.0; r <= radius; r += 1.1) {
			int pts = (int) (r * 9);
			for (int i = 0; i < pts; i++) {
				double ang = 2.0 * Math.PI * i / pts;
				double x = impact.x + Math.cos(ang) * r;
				double z = impact.z + Math.sin(ang) * r;
				level.sendParticles(i % 2 == 0 ? violet : gold, x, impact.y + 0.3, z, 1, 0.08, 0.12, 0.08, 0.0);
				if (i % 3 == 0) {
					level.sendParticles(ParticleTypes.END_ROD, x, impact.y + 0.5, z, 1, 0.08, 0.2, 0.08, 0.05);
				}
			}
		}
		level.sendParticles(ParticleTypes.EXPLOSION, impact.x, impact.y + 0.4, impact.z, 1 + leap.charges / 2, radius * 0.2, 0.2, radius * 0.2, 0.0);
		level.sendParticles(ParticleTypes.END_ROD, impact.x, impact.y + 0.8, impact.z, 16 + leap.charges * 6, 1.2, 0.7, 1.2, 0.12);

		level.playSound(null, impact.x, impact.y, impact.z,
				SoundEvents.MACE_SMASH_GROUND_HEAVY, SoundSource.PLAYERS, 1.15f, 0.85f);
		level.playSound(null, impact.x, impact.y, impact.z,
				SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 1.2f, 0.75f + leap.charges * 0.08f);
		level.playSound(null, impact.x, impact.y, impact.z,
				SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 0.9f, 1.35f);
	}

	static void clear() {
		ACTIVE_LEAPS.clear();
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
		int charge = getCharge(stack);
		String pips = "\u25C6".repeat(charge) + "\u25C7".repeat(MAX_GRAVITY_CHARGE - charge);
		SkyblockTooltip.status(tooltip, "Gravity Charge", pips + " (" + charge + "/" + MAX_GRAVITY_CHARGE + ")",
				charge >= MAX_GRAVITY_CHARGE ? ChatFormatting.GOLD : ChatFormatting.LIGHT_PURPLE);
		tooltip.accept(Component.empty());
		SkyblockTooltip.ability(tooltip, "Gravity Cleave", "RIGHT CLICK");
		SkyblockTooltip.line(tooltip, "Vault forward, pull foes inward, and slam for cosmic AoE scaling with ",
				SkyblockTooltip.hl("Charge", ChatFormatting.LIGHT_PURPLE), ". Strikes build Charge (",
				SkyblockTooltip.hl("+2", ChatFormatting.RED), " dmg at night).");
		SkyblockTooltip.cooldown(tooltip, "2.3s");
	}
}
