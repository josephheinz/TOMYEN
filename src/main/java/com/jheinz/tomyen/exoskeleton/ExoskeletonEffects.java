package com.jheinz.tomyen.exoskeleton;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundLevelEventPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.util.Prediction;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.GunItem;
import com.jheinz.tomyen.ModItems;
import com.jheinz.tomyen.MyMod;
import com.jheinz.tomyen.fishing.fish.Fishes;

/**
 * Server-side runtime for worn exoskeletons and all installed {@link ExoModule}s:
 * <ul>
 * <li>Passive module attribute modifiers (amplified +25% by {@link ExoModule#ALIEN_CAPACITOR}).
 * <li>Covered slot enforcement ({@link ExoskeletonItem#refusal}).
 * <li>Active/triggered module systems: Gyro-Stabilizer Harness, Pneumatic Pile-Drivers, Cryo-Loop Radiator,
 * Kinetic Slam Pistons, Deep-Sea Scrubber &amp; Ballast, Field Auto-Tinker Unit, and Alien Capacitor Bus.
 * </ul>
 */
public final class ExoskeletonEffects {
	private static final int ATTRIBUTE_INTERVAL = 10;
	private static final int CLEANSE_INTERVAL = 80; // 4s
	private static final int TINKER_INTERVAL = 80; // 4s
	private static final int TINKER_OUT_OF_COMBAT_TICKS = 100; // 5s
	private static final int TINKER_SCRAP_BUFFER = 40;
	private static final int KINETIC_STILL_DELAY = 60; // 3s
	private static final int KINETIC_COOLDOWN = 120; // 6s
	private static final float KINETIC_MIN_CHARGE = 35.0f;
	private static final double KINETIC_RADIUS = 4.0;
	private static final int HARDLIGHT_COOLDOWN = 2400; // 120s
	private static final int HARDLIGHT_DRAIN = 40;
	private static final int CAPACITOR_COMBAT_DRAIN_INTERVAL = 200; // 10s
	private static final int CAPACITOR_COMBAT_DRAIN = 2;

	private static final Identifier GYRO_KNOCKBACK = MyMod.id("exo_module.gyro_stabilizer_kb");
	private static final Identifier GYRO_HEAVY_SPEED = MyMod.id("exo_module.gyro_stabilizer_heavy_speed");

	private static final DustParticleOptions HARDLIGHT_EMERALD = new DustParticleOptions(0x49F588, 1.15f);
	private static final DustParticleOptions HARDLIGHT_VIOLET = new DustParticleOptions(0xB366FF, 1.15f);

	private static final class PlayerState {
		float kineticCharge;
		int stillTicks;
		int lastSlamTick = -KINETIC_COOLDOWN;
		double lastFallDistance;
		boolean wasOnGround = true;
		Vec3 lastPos;

		int lastDamageTakenTick = -TINKER_OUT_OF_COMBAT_TICKS;
		int lastCombatTick = -CAPACITOR_COMBAT_DRAIN_INTERVAL;
		int repairBuffer;
		int nextHardlightTick;
	}

	private static final Map<UUID, PlayerState> STATES = new HashMap<>();
	private static boolean piledriving;
	private static boolean kineticDischarging;

	private ExoskeletonEffects() {
	}

	public static void initialize() {
		ServerTickEvents.END_SERVER_TICK.register(ExoskeletonEffects::tick);
		ServerLivingEntityEvents.ALLOW_DAMAGE.register(ExoskeletonEffects::allowDamage);
		ServerLivingEntityEvents.AFTER_DAMAGE.register(ExoskeletonEffects::afterDamage);
		PlayerBlockBreakEvents.AFTER.register(ExoskeletonEffects::afterBlockBreak);
		ServerPlayerEvents.LEAVE.register(player -> STATES.remove(player.getUUID()));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> STATES.clear());
	}

	private static PlayerState state(ServerPlayer player) {
		return STATES.computeIfAbsent(player.getUUID(), id -> new PlayerState());
	}

	// ------------------------------------------------------------------------------------------ Tick loop

	private static void tick(MinecraftServer server) {
		int now = server.getTickCount();
		boolean syncAttributes = now % ATTRIBUTE_INTERVAL == 0;
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (!player.isAlive() || player.isSpectator()) {
				continue;
			}
			Set<ExoModule> active = ExoskeletonItem.activeModules(player);
			if (syncAttributes) {
				applyModules(player, active);
				applyGyroDynamicModifiers(player, active);
			}
			if (!ExoskeletonItem.isWearing(player)) {
				continue;
			}
			if (syncAttributes) {
				clearCoveredSlots(player);
				if (active.contains(ExoModule.NUTRIENT_INJECTOR)) {
					player.getFoodData().setFoodLevel(20);
					player.getFoodData().setSaturation(20.0f);
				}
			}
			if (active.contains(ExoModule.KINETIC_SLAM)) {
				tickKineticSlam(player, state(player), now);
			}
			if (active.contains(ExoModule.DEEP_SEA_SCRUBBER)) {
				tickDeepSeaScrubber(player, now);
			}
			if (now % TINKER_INTERVAL == 0 && active.contains(ExoModule.AUTO_TINKER)) {
				tickAutoTinker(player, state(player), now);
			}
			if (now % CAPACITOR_COMBAT_DRAIN_INTERVAL == 0 && active.contains(ExoModule.ALIEN_CAPACITOR)) {
				tickAlienCapacitorDrain(player, state(player), now);
			}
		}
	}

	private static void applyModules(ServerPlayer player, Set<ExoModule> active) {
		double capacitorScale = active.contains(ExoModule.ALIEN_CAPACITOR) ? 1.25 : 1.0;
		for (ExoModule module : ExoModule.values()) {
			for (ExoModule.Bonus bonus : module.bonuses()) {
				AttributeInstance attribute = player.getAttribute(bonus.attribute());
				if (attribute == null) {
					continue;
				}
				if (active.contains(module)) {
					double scale = module == ExoModule.ALIEN_CAPACITOR ? 1.0 : capacitorScale;
					AttributeModifier desired = module.modifier(bonus, scale);
					AttributeModifier existing = attribute.getModifier(module.modifierId());
					// Only update when missing or changed (e.g. Alien Capacitor toggled) to avoid packet spam.
					if (existing == null || existing.amount() != desired.amount() || existing.operation() != desired.operation()) {
						attribute.removeModifier(module.modifierId());
						attribute.addTransientModifier(desired);
					}
				} else {
					attribute.removeModifier(module.modifierId());
				}
			}
		}
	}

	/** Gyro-Stabilizer Harness: +1.0 knockback resistance while holding a gun, and negates heavy gun speed slow. */
	private static void applyGyroDynamicModifiers(ServerPlayer player, Set<ExoModule> active) {
		boolean gyro = active.contains(ExoModule.GYRO_STABILIZER);
		ItemStack main = player.getMainHandItem();
		ItemStack off = player.getOffhandItem();
		boolean holdingGun = gyro && (main.getItem() instanceof GunItem || off.getItem() instanceof GunItem);
		syncTransient(player, Attributes.KNOCKBACK_RESISTANCE, GYRO_KNOCKBACK, holdingGun, 1.0,
				AttributeModifier.Operation.ADD_VALUE);

		double heavyPenalty = gyro && main.getItem() instanceof GunItem ? negativeSpeedPenalty(main) : 0.0;
		// Compensate ADD_MULTIPLIED_TOTAL penalty p (< 0) with (1 / (1 + p)) - 1.
		double counter = heavyPenalty < -0.001 && heavyPenalty > -0.95 ? (1.0 / (1.0 + heavyPenalty)) - 1.0 : 0.0;
		syncTransient(player, Attributes.MOVEMENT_SPEED, GYRO_HEAVY_SPEED, counter > 0.0, counter,
				AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
	}

	private static double negativeSpeedPenalty(ItemStack stack) {
		ItemAttributeModifiers modifiers = stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
		double total = 0.0;
		for (ItemAttributeModifiers.Entry entry : modifiers.modifiers()) {
			if (entry.attribute().equals(Attributes.MOVEMENT_SPEED)
					&& entry.modifier().operation() == AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL
					&& entry.modifier().amount() < 0.0) {
				total += entry.modifier().amount();
			}
		}
		return total;
	}

	private static void syncTransient(ServerPlayer player, Holder<Attribute> attribute, Identifier id, boolean on,
			double amount, AttributeModifier.Operation operation) {
		AttributeInstance instance = player.getAttribute(attribute);
		if (instance == null) {
			return;
		}
		if (on) {
			AttributeModifier existing = instance.getModifier(id);
			if (existing == null || Math.abs(existing.amount() - amount) > 1e-4 || existing.operation() != operation) {
				instance.removeModifier(id);
				instance.addTransientModifier(new AttributeModifier(id, amount, operation));
			}
		} else {
			instance.removeModifier(id);
		}
	}

	private static void clearCoveredSlots(ServerPlayer player) {
		ItemStack suit = player.getItemBySlot(EquipmentSlot.CHEST);
		for (EquipmentSlot slot : ExoskeletonItem.coveredSlots()) {
			ItemStack worn = player.getItemBySlot(slot);
			if (!ExoskeletonItem.mayStayWithSuit(suit, worn, slot)) {
				player.setItemSlot(slot, ItemStack.EMPTY);
				if (!player.getInventory().add(worn)) {
					player.drop(worn, false, Prediction.SERVER_ONLY);
				}
			}
		}
	}

	// ------------------------------------------------------------------------------------------ Cryo-Loop Radiator

	/** Cryo-Loop Radiator: reduces fire, lava, and freeze damage by 50%. Called from LivingEntityExoSocketsMixin. */
	public static float modifyIncomingDamage(LivingEntity entity, DamageSource source, float damage) {
		if (damage <= 0.0f || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return damage;
		}
		if (ExoskeletonItem.hasCryoLoop(entity)
				&& (source.is(DamageTypeTags.IS_FIRE) || source.is(DamageTypes.LAVA) || source.is(DamageTypeTags.IS_FREEZING))) {
			return damage * 0.5f;
		}
		return damage;
	}

	// ------------------------------------------------------------------------------------------ Pneumatic Pile-Drivers

	private static void afterBlockBreak(net.minecraft.world.level.Level level, net.minecraft.world.entity.player.Player player,
			BlockPos pos, BlockState state, net.minecraft.world.level.block.entity.BlockEntity blockEntity) {
		if (!(player instanceof ServerPlayer serverPlayer) || !(level instanceof ServerLevel serverLevel)) {
			return;
		}
		if (!ExoskeletonItem.activeModules(serverPlayer).contains(ExoModule.PNEUMATIC_PILEDRIVER)) {
			return;
		}
		// Mild extra hunger exhaustion per block mined.
		serverPlayer.causeFoodExhaustion(0.01f);

		if (piledriving || !serverPlayer.isShiftKeyDown()) {
			return;
		}
		ItemStack tool = serverPlayer.getMainHandItem();
		if (tool.isEmpty() || !tool.is(ItemTags.PICKAXES)) {
			return;
		}
		// Punch a clean 1x2 vertical shaft: below by default, or above when looking upward.
		BlockPos extraPos = serverPlayer.getXRot() < -35.0f ? pos.above() : pos.below();
		BlockState extraState = serverLevel.getBlockState(extraPos);
		float extraHardness = extraState.getDestroySpeed(serverLevel, extraPos);
		float origHardness = state.getDestroySpeed(serverLevel, pos);
		if (extraState.isAir() || extraHardness < 0.0f || extraState.getFluidState().isSource()) {
			return;
		}
		if (!tool.isCorrectToolForDrops(extraState)) {
			return;
		}
		if (origHardness >= 0.0f && extraHardness > Math.max(origHardness + 4.0f, origHardness * 2.5f)) {
			return;
		}
		piledriving = true;
		try {
			serverPlayer.connection.send(new ClientboundLevelEventPacket(
					LevelEvent.PARTICLES_AND_SOUND_DESTROY_BLOCK, extraPos, Block.getId(extraState), false));
			if (serverPlayer.gameMode.destroyBlock(extraPos)) {
				serverLevel.playSound(null, extraPos, SoundEvents.PISTON_EXTEND, SoundSource.PLAYERS, 0.35f, 1.45f);
			}
		} finally {
			piledriving = false;
		}
	}

	// ------------------------------------------------------------------------------------------ Kinetic Slam Pistons

	private static void tickKineticSlam(ServerPlayer player, PlayerState state, int now) {
		Vec3 pos = player.position();
		double horiz = state.lastPos == null ? 0.0 : pos.subtract(state.lastPos).horizontalDistance();
		boolean onGround = player.onGround();

		if (!onGround) {
			if (player.getDeltaMovement().y < -0.1) {
				state.kineticCharge = Math.min(100.0f, state.kineticCharge + 1.8f);
			}
			state.lastFallDistance = Math.max(state.lastFallDistance, player.fallDistance);
			state.stillTicks = 0;
		} else {
			if (player.isSprinting() && horiz > 0.02) {
				state.kineticCharge = Math.min(100.0f, state.kineticCharge + 1.2f);
				state.stillTicks = 0;
			} else if (horiz < 0.01) {
				state.stillTicks++;
				if (state.stillTicks > KINETIC_STILL_DELAY && state.kineticCharge > 0.0f) {
					state.kineticCharge = Math.max(0.0f, state.kineticCharge - 1.5f);
				}
			} else {
				state.stillTicks = 0;
			}
		}

		// Landing trigger: fell 3+ blocks with >= 35 charge and off 6s cooldown.
		if (!state.wasOnGround && onGround) {
			if (state.lastFallDistance >= 3.0 && !player.isInWater()
					&& state.kineticCharge >= KINETIC_MIN_CHARGE && now - state.lastSlamTick >= KINETIC_COOLDOWN) {
				dischargeKineticSlam(player, state, now);
			}
			state.lastFallDistance = 0.0;
		}

		state.wasOnGround = onGround;
		state.lastPos = pos;
	}

	private static void dischargeKineticSlam(ServerPlayer player, PlayerState state, int now) {
		ServerLevel level = player.level();
		float charge = state.kineticCharge;
		state.kineticCharge = 0.0f;
		state.lastSlamTick = now;

		float damage = 4.0f + 6.0f * Mth.clamp((charge - KINETIC_MIN_CHARGE) / (100.0f - KINETIC_MIN_CHARGE), 0.0f, 1.0f);
		Vec3 center = player.position();

		kineticDischarging = true;
		try {
			DamageSource source = level.damageSources().playerAttack(player);
			for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class,
					player.getBoundingBox().inflate(KINETIC_RADIUS, 2.0, KINETIC_RADIUS),
					e -> e != player && e.isAlive() && !e.isSpectator())) {
				double dist = target.distanceTo(player);
				if (dist > KINETIC_RADIUS) {
					continue;
				}
				float falloff = (float) (1.0 - (dist / KINETIC_RADIUS) * 0.35);
				target.hurtServer(level, source, damage * falloff);
				Vec3 away = target.position().subtract(center).horizontal();
				away = away.lengthSqr() < 1e-4 ? Vec3.ZERO : away.normalize();
				target.push(away.x * (0.65 * falloff), 0.42 + 0.12 * falloff, away.z * (0.65 * falloff));
				target.needsSync = true;
			}
		} finally {
			kineticDischarging = false;
		}

		BlockState ground = level.getBlockState(player.blockPosition().below());
		if (!ground.isAir()) {
			BlockParticleOption dust = new BlockParticleOption(ParticleTypes.BLOCK, ground);
			for (int i = 0; i < 18; i++) {
				float angle = Mth.TWO_PI * i / 18.0f;
				double r = KINETIC_RADIUS * 0.55;
				level.sendParticles(dust, center.x + Mth.cos(angle) * r, center.y + 0.12, center.z + Mth.sin(angle) * r,
						3, 0.25, 0.06, 0.25, 0.08);
			}
		}
		level.sendParticles(ParticleTypes.CLOUD, center.x, center.y + 0.2, center.z, 22, 1.4, 0.1, 1.4, 0.07);
		level.playSound(null, center.x, center.y, center.z, SoundEvents.PISTON_EXTEND, SoundSource.PLAYERS, 1.1f, 0.55f);
		level.playSound(null, center.x, center.y, center.z, SoundEvents.MACE_SMASH_GROUND, SoundSource.PLAYERS, 0.85f, 0.85f);
		player.sendOverlayMessage(Component.translatable("message.tomyen.exo.kinetic_slam", Math.round(charge))
				.withStyle(ChatFormatting.GREEN));
	}

	// ------------------------------------------------------------------------------------------ Deep-Sea Scrubber & Ballast

	private static void tickDeepSeaScrubber(ServerPlayer player, int now) {
		if (player.getAirSupply() < player.getMaxAirSupply()) {
			player.setAirSupply(player.getMaxAirSupply());
		}
		if (player.isInWater()) {
			Vec3 vel = player.getDeltaMovement();
			if (player.isShiftKeyDown() && !player.onGround()) {
				// Ballast clamp: gently sink downward toward the seabed.
				double targetY = Math.max(-0.26, vel.y - 0.12);
				player.setDeltaMovement(vel.x, targetY, vel.z);
				player.needsSync = true;
			} else if (!player.isShiftKeyDown() && vel.horizontalDistanceSqr() > 0.002) {
				// Mild surface/swim drag trade-off when not sneaking.
				player.setDeltaMovement(vel.x * 0.94, vel.y, vel.z * 0.94);
			}
		}
		if (now % CLEANSE_INTERVAL == 0) {
			player.removeEffect(MobEffects.POISON);
			player.removeEffect(MobEffects.WITHER);
			player.removeEffect(MobEffects.BLINDNESS);
			player.removeEffect(MobEffects.DARKNESS);
			player.removeEffect(MobEffects.NAUSEA);
		}
	}

	// ------------------------------------------------------------------------------------------ Field Auto-Tinker Unit

	private static void tickAutoTinker(ServerPlayer player, PlayerState state, int now) {
		if (now - state.lastDamageTakenTick < TINKER_OUT_OF_COMBAT_TICKS) {
			return;
		}
		ItemStack suit = player.getItemBySlot(EquipmentSlot.CHEST);
		if (!(suit.getItem() instanceof ExoskeletonItem)) {
			return;
		}

		// 1. Repair 1 durability on the first damaged socketed armor/gear piece inside the Exoskeleton.
		boolean[] repairedSocketed = {false};
		ExoSockets.edit(suit, (slot, stack) -> {
			if (!repairedSocketed[0] && stack.isDamageableItem() && stack.isDamaged() && consumeTinkerUnit(player, state)) {
				stack.setDamageValue(stack.getDamageValue() - 1);
				repairedSocketed[0] = true;
			}
		});

		// 2. Also repair 1 durability on the held tool/gun (mainhand, or offhand if mainhand is undamaged).
		ItemStack held = player.getMainHandItem();
		if (!held.isDamageableItem() || !held.isDamaged()) {
			held = player.getOffhandItem();
		}
		if (held.isDamageableItem() && held.isDamaged() && consumeTinkerUnit(player, state)) {
			held.setDamageValue(held.getDamageValue() - 1);
		}
	}

	private static boolean consumeTinkerUnit(ServerPlayer player, PlayerState state) {
		if (state.repairBuffer > 0) {
			state.repairBuffer--;
			return true;
		}
		if (player.totalExperience > 0 || player.experienceLevel > 0 || player.experienceProgress > 0.0f) {
			player.giveExperiencePoints(-1);
			return true;
		}
		// Auto-consume 1 Rusty Scrap or Tech Scrap from inventory into a 40-durability repair buffer.
		Inventory inv = player.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack stack = inv.getItem(i);
			if (stack.is(Fishes.RUSTY_SCRAP) || stack.is(ModItems.TECH_SCRAP)) {
				stack.shrink(1);
				state.repairBuffer = TINKER_SCRAP_BUFFER - 1;
				ServerLevel level = player.level();
				level.sendParticles(ParticleTypes.ELECTRIC_SPARK, player.getX(), player.getY(0.65), player.getZ(),
						6, 0.25, 0.25, 0.25, 0.05);
				level.playSound(null, player.getX(), player.getY(), player.getZ(),
						SoundEvents.ANVIL_USE, SoundSource.PLAYERS, 0.22f, 1.85f);
				return true;
			}
		}
		return false;
	}

	// ------------------------------------------------------------------------------------------ Alien Capacitor Bus

	private static void tickAlienCapacitorDrain(ServerPlayer player, PlayerState state, int now) {
		if (now - state.lastCombatTick > CAPACITOR_COMBAT_DRAIN_INTERVAL) {
			return;
		}
		ItemStack suit = player.getItemBySlot(EquipmentSlot.CHEST);
		if (suit.getItem() instanceof ExoskeletonItem && !player.hasInfiniteMaterials()) {
			suit.hurtAndBreak(CAPACITOR_COMBAT_DRAIN, player, EquipmentSlot.CHEST);
		}
	}

	/** Alien Capacitor Bus: Hard-Light Fail-Safe absorbs 1 lethal hit every 120s. */
	private static boolean allowDamage(LivingEntity entity, DamageSource source, float amount) {
		if (!(entity instanceof ServerPlayer player) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return true;
		}
		if (amount < player.getHealth() + player.getAbsorptionAmount()) {
			return true;
		}
		if (!ExoskeletonItem.activeModules(player).contains(ExoModule.ALIEN_CAPACITOR)) {
			return true;
		}
		ServerLevel level = player.level();
		int now = level.getServer().getTickCount();
		PlayerState state = state(player);
		if (now < state.nextHardlightTick) {
			return true;
		}
		state.nextHardlightTick = now + HARDLIGHT_COOLDOWN;
		player.setHealth(Math.min(player.getMaxHealth(), 4.0f));
		player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 40, 3));

		Vec3 center = player.position();
		for (LivingEntity nearby : level.getEntitiesOfClass(LivingEntity.class,
				player.getBoundingBox().inflate(5.0, 2.5, 5.0),
				e -> e != player && e.isAlive() && !e.isSpectator())) {
			Vec3 away = nearby.position().subtract(center).horizontal();
			away = away.lengthSqr() < 1e-4 ? new Vec3(0.0, 0.0, 1.0) : away.normalize();
			nearby.push(away.x * 1.15, 0.45, away.z * 1.15);
			nearby.needsSync = true;
		}
		level.sendParticles(HARDLIGHT_EMERALD, center.x, center.y + 0.9, center.z, 26, 0.55, 0.65, 0.55, 0.06);
		level.sendParticles(HARDLIGHT_VIOLET, center.x, center.y + 0.9, center.z, 22, 0.55, 0.65, 0.55, 0.06);
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, center.x, center.y + 1.0, center.z, 18, 0.6, 0.6, 0.6, 0.15);
		level.playSound(null, center.x, center.y, center.z, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.95f, 1.45f);
		level.playSound(null, center.x, center.y, center.z, SoundEvents.SHIELD_BREAK, SoundSource.PLAYERS, 0.85f, 1.2f);
		player.sendOverlayMessage(Component.translatable("message.tomyen.exo.hardlight_failsafe")
				.withStyle(ChatFormatting.GREEN));

		ItemStack suit = player.getItemBySlot(EquipmentSlot.CHEST);
		if (suit.getItem() instanceof ExoskeletonItem && !player.hasInfiniteMaterials()) {
			suit.hurtAndBreak(HARDLIGHT_DRAIN, player, EquipmentSlot.CHEST);
		}
		return false;
	}

	private static void afterDamage(LivingEntity victim, DamageSource source, float baseDamage, float damageTaken, boolean blocked) {
		if (blocked || damageTaken <= 0.0f || !(victim.level() instanceof ServerLevel level)) {
			return;
		}
		int now = level.getServer().getTickCount();

		if (victim instanceof ServerPlayer defender) {
			PlayerState state = state(defender);
			state.lastDamageTakenTick = now;
			state.lastCombatTick = now;
			if (ExoskeletonItem.activeModules(defender).contains(ExoModule.KINETIC_SLAM)) {
				state.kineticCharge = Math.min(100.0f, state.kineticCharge + 15.0f);
				state.stillTicks = 0;
			}
		}

		if (source.getEntity() instanceof ServerPlayer attacker && victim != attacker) {
			PlayerState state = state(attacker);
			state.lastCombatTick = now;

			// Kinetic Slam: sprinting jump-crit discharge.
			if (!kineticDischarging
					&& source.getDirectEntity() == attacker
					&& !source.is(DamageTypeTags.IS_PROJECTILE)
					&& ExoskeletonItem.activeModules(attacker).contains(ExoModule.KINETIC_SLAM)
					&& !attacker.onGround() && attacker.fallDistance > 0.0f
					&& (attacker.isSprinting() || attacker.getDeltaMovement().horizontalDistanceSqr() > 0.02)
					&& state.kineticCharge >= KINETIC_MIN_CHARGE
					&& now - state.lastSlamTick >= KINETIC_COOLDOWN) {
				dischargeKineticSlam(attacker, state, now);
			}
		}
	}
}
