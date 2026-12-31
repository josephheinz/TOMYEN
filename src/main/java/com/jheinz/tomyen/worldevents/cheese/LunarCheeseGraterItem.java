package com.jheinz.tomyen.worldevents.cheese;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import com.jheinz.tomyen.equipment.EquipmentEffects;

/**
 * Lunar Cheese Grater:
 * <ul>
 *   <li><b>Ultra-Fast Cheese Mining:</b> 36.0f destroy speed on Moon Cheese Block &amp; Crusted Moon Cheese.</li>
 *   <li><b>2x Moon Cheese Wedge Yield:</b> Drops extra wedges when breaking either cheese block (non-creative, no Silk Touch).</li>
 *   <li><b>Anti-Cheese-Armor Shredder:</b> Deals +3.5 bonus damage per worn Moon Cheese Armor piece (up to +14.0!),
 *       grates +8 extra durability off each Moon Cheese Armor piece, and pops edible Moon Cheese Wedges off on crits or
 *       35% of hits! Against other armor, rasps +1.5 bonus damage, 2 durability off a random piece, and crisp knockback.</li>
 * </ul>
 */
public class LunarCheeseGraterItem extends Item {
	private static final float CHEESE_GRATE_SPEED = 36.0f;
	private static final float BONUS_DAMAGE_PER_CHEESE_PIECE = 3.5f;
	private static final int CHEESE_ARMOR_DURABILITY_SHRED = 8;
	private static final float WEDGE_POP_CHANCE = 0.35f;

	private static final float OTHER_ARMOR_BONUS_DAMAGE = 1.5f;
	private static final int OTHER_ARMOR_DURABILITY_RASP = 2;
	private static final double OTHER_ARMOR_KNOCKBACK = 0.45;

	public LunarCheeseGraterItem(Properties properties) {
		super(properties);
	}

	@Override
	public float getDestroySpeed(ItemStack stack, BlockState state) {
		if (MoonCheeseGear.isCheeseBlock(state)) {
			return CHEESE_GRATE_SPEED;
		}
		return super.getDestroySpeed(stack, state);
	}

	@Override
	public boolean isCorrectToolForDrops(ItemStack stack, BlockState state) {
		if (MoonCheeseGear.isCheeseBlock(state)) {
			return true;
		}
		return super.isCorrectToolForDrops(stack, state);
	}

	@Override
	public boolean mineBlock(ItemStack stack, Level level, BlockState state, BlockPos pos, LivingEntity miner) {
		if (level instanceof ServerLevel serverLevel && MoonCheeseGear.isCheeseBlock(state)) {
			boolean creative = miner instanceof Player p && p.isCreative();
			if (!creative && !hasSilkTouch(stack)) {
				RandomSource rng = serverLevel.getRandom();
				int extraWedges = state.is(MoonCheese.MOON_CHEESE_BLOCK)
						? 3 + rng.nextInt(2)   // +3..4 extra wedges (2x total!)
						: 2 + rng.nextInt(2);  // +2..3 extra wedges for Crusted Moon Cheese (2x total!)
				Block.popResource(serverLevel, pos, new ItemStack(MoonCheese.MOON_CHEESE_WEDGE, extraWedges));
			}
			serverLevel.sendParticles(
					new BlockParticleOption(ParticleTypes.BLOCK, state),
					pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
					18, 0.35, 0.35, 0.35, 0.14);
			serverLevel.playSound(null, pos, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 0.75f, 1.5f);
		}
		return super.mineBlock(stack, level, state, pos, miner);
	}

	@Override
	public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
		super.hurtEnemy(stack, target, attacker);
		if (!(attacker.level() instanceof ServerLevel level)) {
			return;
		}
		if (target.isInvulnerable() || (target instanceof Player p && (p.isCreative() || p.isSpectator()))) {
			return;
		}

		DamageSource source = attacker instanceof Player player
				? level.damageSources().playerAttack(player)
				: level.damageSources().mobAttack(attacker);

		int cheesePieces = MoonCheeseGear.countMoonCheeseArmor(target);
		if (cheesePieces > 0) {
			// HUGE bonus damage vs. Moon Cheese Armor (+3.5 per piece, up to +14.0!).
			float bonus = BONUS_DAMAGE_PER_CHEESE_PIECE * cheesePieces;
			EquipmentEffects.dealBonusDamage(level, target, source, bonus);

			// Grate +8 extra durability off EACH worn Moon Cheese Armor piece.
			for (EquipmentSlot slot : MoonCheeseGear.ARMOR_SLOTS) {
				ItemStack worn = target.getItemBySlot(slot);
				if (MoonCheeseGear.isMoonCheeseArmor(worn)) {
					worn.hurtAndBreak(CHEESE_ARMOR_DURABILITY_SHRED, target, slot);
				}
			}

			// Dramatic shower of golden cheese-shred particles + metallic grating rasp.
			level.sendParticles(
					new BlockParticleOption(ParticleTypes.BLOCK, MoonCheese.MOON_CHEESE_BLOCK.defaultBlockState()),
					target.getX(), target.getY(0.55), target.getZ(),
					24, 0.4, 0.45, 0.4, 0.18);
			level.playSound(null, target.getX(), target.getY(), target.getZ(),
					SoundEvents.GRINDSTONE_USE, SoundSource.PLAYERS, 1.0f, 1.4f);

			// On crits or 35% chance, pop a real edible Moon Cheese Wedge straight off the grated armor!
			boolean isCrit = attacker instanceof Player p
					&& !p.onGround() && p.fallDistance > 0.0f && !p.isInWater() && !p.onClimbable();
			if (isCrit || level.getRandom().nextFloat() < WEDGE_POP_CHANCE) {
				ItemEntity wedge = new ItemEntity(level, target.getX(), target.getY(0.65), target.getZ(),
						new ItemStack(MoonCheese.MOON_CHEESE_WEDGE));
				RandomSource rng = level.getRandom();
				wedge.setDeltaMovement(
						(rng.nextDouble() - 0.5) * 0.28,
						0.28 + rng.nextDouble() * 0.12,
						(rng.nextDouble() - 0.5) * 0.28);
				wedge.setDefaultPickUpDelay();
				level.addFreshEntity(wedge);
			}
			return;
		}

		// Against any other worn armor: slight armor-rasping bonus + 2 durability rub + crisp knockback.
		List<EquipmentSlot> wornArmorSlots = new ArrayList<>(4);
		for (EquipmentSlot slot : MoonCheeseGear.ARMOR_SLOTS) {
			if (!target.getItemBySlot(slot).isEmpty()) {
				wornArmorSlots.add(slot);
			}
		}
		if (!wornArmorSlots.isEmpty()) {
			EquipmentEffects.dealBonusDamage(level, target, source, OTHER_ARMOR_BONUS_DAMAGE);
			EquipmentSlot chosen = wornArmorSlots.get(level.getRandom().nextInt(wornArmorSlots.size()));
			target.getItemBySlot(chosen).hurtAndBreak(OTHER_ARMOR_DURABILITY_RASP, target, chosen);

			double dx = attacker.getX() - target.getX();
			double dz = attacker.getZ() - target.getZ();
			if (dx * dx + dz * dz > 1e-6) {
				target.knockback(OTHER_ARMOR_KNOCKBACK, dx, dz, source, OTHER_ARMOR_BONUS_DAMAGE);
				target.needsSync = true;
			}
			level.sendParticles(ParticleTypes.CRIT,
					target.getX(), target.getY(0.55), target.getZ(), 10, 0.3, 0.35, 0.3, 0.15);
			level.sendParticles(ParticleTypes.SCRAPE,
					target.getX(), target.getY(0.55), target.getZ(), 8, 0.3, 0.35, 0.3, 0.1);
			level.playSound(null, target.getX(), target.getY(), target.getZ(),
					SoundEvents.GRINDSTONE_USE, SoundSource.PLAYERS, 0.65f, 1.6f);
		}
	}

	private static boolean hasSilkTouch(ItemStack stack) {
		ItemEnchantments enchantments = stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
		for (var holder : enchantments.keySet()) {
			if (holder.is(Enchantments.SILK_TOUCH)) {
				return true;
			}
		}
		return false;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
			Consumer<Component> tooltip, TooltipFlag flag) {
		tooltip.accept(Component.translatable("tooltip.tomyen.lunar_cheese_grater.mining")
				.withStyle(ChatFormatting.YELLOW));
		tooltip.accept(Component.translatable("tooltip.tomyen.lunar_cheese_grater.armor_shred")
				.withStyle(ChatFormatting.GOLD));
	}
}
