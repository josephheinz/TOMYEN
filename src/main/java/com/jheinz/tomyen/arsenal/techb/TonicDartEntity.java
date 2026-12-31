package com.jheinz.tomyen.arsenal.techb;

import java.util.Optional;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;

import com.jheinz.tomyen.ModEffects;
import com.jheinz.tomyen.herbalism.HerbalCoating;
import com.jheinz.tomyen.herbalism.HerbalRemedies;
import com.jheinz.tomyen.herbalism.Herbalism;
import com.jheinz.tomyen.silver.EvilBane;

/**
 * Pressurized glass-vial dart fired by the {@link ApothecaryInjectorItem}.
 * Heals &amp; buffs allies (players, villagers, tamed mobs, passive animals) or damages &amp; debuffs hostiles.
 */
public class TonicDartEntity extends ThrowableItemProjectile {
	private static final EntityDataAccessor<Integer> DATA_COLOR = SynchedEntityData.defineId(
			TonicDartEntity.class, EntityDataSerializers.INT);

	private ApothecaryInjectorItem.InjectorLoad load = ApothecaryInjectorItem.InjectorLoad.DEFAULT;

	public TonicDartEntity(EntityType<? extends TonicDartEntity> type, Level level) {
		super(type, level);
	}

	public TonicDartEntity(Level level, LivingEntity shooter, ApothecaryInjectorItem.InjectorLoad load) {
		super(TechWeaponsB.TONIC_DART, shooter, level, new ItemStack(Items.GLASS_BOTTLE));
		this.load = load;
		this.entityData.set(DATA_COLOR, load.colorRgb());
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_COLOR, 0x3AD962);
	}

	@Override
	protected Item getDefaultItem() {
		return Items.GLASS_BOTTLE;
	}

	@Override
	protected double getDefaultGravity() {
		return 0.014;
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide()) {
			int rgb = entityData.get(DATA_COLOR);
			level().addParticle(new DustParticleOptions(rgb, 0.85f), getX(), getY(), getZ(), 0.0, 0.0, 0.0);
		} else if (tickCount > 120) {
			discard();
		}
	}

	@Override
	protected void onHitEntity(EntityHitResult result) {
		super.onHitEntity(result);
		if (!(level() instanceof ServerLevel serverLevel)) {
			return;
		}
		Entity target = result.getEntity();
		if (target instanceof LivingEntity living) {
			Entity owner = getOwner();
			if (isAlly(living, owner)) {
				applyAllyBuff(serverLevel, living, owner);
			} else {
				applyHostileDebuff(serverLevel, living, owner);
			}
		}
		discard();
	}

	@Override
	protected void onHitBlock(BlockHitResult result) {
		super.onHitBlock(result);
		if (level() instanceof ServerLevel serverLevel) {
			int rgb = entityData.get(DATA_COLOR);
			serverLevel.sendParticles(new DustParticleOptions(rgb, 1.0f),
					getX(), getY(), getZ(), 10, 0.25, 0.25, 0.25, 0.04);
			serverLevel.playSound(null, getX(), getY(), getZ(),
					SoundEvents.GLASS_BREAK, SoundSource.NEUTRAL, 0.45f, 1.7f);
			discard();
		}
	}

	private static boolean isAlly(LivingEntity target, Entity owner) {
		if (target instanceof Enemy) {
			return false;
		}
		if (target instanceof Player || target instanceof AbstractVillager || target instanceof IronGolem) {
			return true;
		}
		if (target instanceof TamableAnimal tamable && tamable.isTame()) {
			return true;
		}
		return target instanceof Animal && !(target instanceof Enemy);
	}

	private void applyAllyBuff(ServerLevel level, LivingEntity ally, Entity owner) {
		ally.heal(3.0f);
		ally.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 120, 0), owner);
		ally.addEffect(new MobEffectInstance(MobEffects.SPEED, 160, 0), owner);

		switch (load.kind()) {
			case "anti_radiation_tea" -> {
				HerbalRemedies.easeRadiation(ally, 4 * 60 * 20);
				ally.addEffect(new MobEffectInstance(Herbalism.RADIOPROTECTION, 2 * 60 * 20, 0), owner);
			}
			case "calming_tea" -> {
				ally.removeEffect(MobEffects.NAUSEA);
				ally.addEffect(new MobEffectInstance(Herbalism.CALM, 3 * 60 * 20, 0), owner);
				ally.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 140, 1), owner);
			}
			case "vigor_tonic" -> {
				ally.removeEffect(MobEffects.WEAKNESS);
				ally.addEffect(new MobEffectInstance(MobEffects.SPEED, 2 * 60 * 20, 1), owner);
				ally.addEffect(new MobEffectInstance(MobEffects.HASTE, 2 * 60 * 20, 1), owner);
			}
			case "moonpetal_tea" -> {
				ally.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 3 * 60 * 20, 0), owner);
				ally.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 160, 0), owner);
			}
			case "hexbreaker_tea" -> {
				ally.removeEffect(MobEffects.POISON);
				ally.removeEffect(MobEffects.WITHER);
				ally.removeEffect(MobEffects.WEAKNESS);
				ally.removeEffect(MobEffects.SLOWNESS);
				ally.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 300, 0), owner);
			}
			case "yarrow_poultice" -> {
				ally.removeEffect(ModEffects.BLEEDING);
				ally.heal(4.0f);
				ally.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 140, 1), owner);
			}
			case "potion" -> load.potion().ifPresent(contents ->
					contents.forEachEffect(effect -> ally.addEffect(new MobEffectInstance(effect), owner), 1.0f));
			default -> {
			}
		}

		level.sendParticles(ParticleTypes.HAPPY_VILLAGER, ally.getX(), ally.getY(0.6), ally.getZ(),
				10, 0.4, 0.4, 0.4, 0.05);
		level.sendParticles(new DustParticleOptions(load.colorRgb(), 1.1f), ally.getX(), ally.getY(0.5), ally.getZ(),
				12, 0.35, 0.4, 0.35, 0.03);
		level.playSound(null, ally.getX(), ally.getY(), ally.getZ(),
				SoundEvents.SPLASH_POTION_BREAK, SoundSource.PLAYERS, 0.65f, 1.35f);
	}

	private void applyHostileDebuff(ServerLevel level, LivingEntity foe, Entity owner) {
		float dmg = "wolfsbane_paste".equals(load.kind()) ? 7.0f : 5.5f;
		if ("wolfsbane_paste".equals(load.kind()) && HerbalCoating.isBeast(foe)) {
			dmg = 10.0f;
			if (foe instanceof EvilBane.Wary wary) {
				wary.struckBySilver();
			}
		}
		foe.hurtServer(level, level.damageSources().thrown(this, owner), dmg);
		foe.addEffect(new MobEffectInstance(MobEffects.POISON, 120, 0), owner);
		foe.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 140, 0), owner);

		switch (load.kind()) {
			case "wolfsbane_paste" -> {
				foe.addEffect(new MobEffectInstance(MobEffects.POISON, 160, 1), owner);
				foe.addEffect(new MobEffectInstance(MobEffects.WITHER, 100, 0), owner);
			}
			case "anti_radiation_tea" -> foe.addEffect(new MobEffectInstance(MobEffects.WITHER, 100, 0), owner);
			case "calming_tea", "vigor_tonic" -> foe.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 140, 1), owner);
			case "moonpetal_tea" -> foe.addEffect(new MobEffectInstance(MobEffects.GLOWING, 240, 0), owner);
			case "potion" -> load.potion().ifPresent(contents ->
					contents.forEachEffect(effect -> foe.addEffect(new MobEffectInstance(effect), owner), 1.0f));
			default -> {
			}
		}

		level.sendParticles(new DustParticleOptions(load.colorRgb(), 1.2f), foe.getX(), foe.getY(0.55), foe.getZ(),
				14, 0.35, 0.4, 0.35, 0.04);
		level.playSound(null, foe.getX(), foe.getY(), foe.getZ(),
				SoundEvents.SPLASH_POTION_BREAK, SoundSource.PLAYERS, 0.7f, 0.9f);
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.store("load", ApothecaryInjectorItem.InjectorLoad.CODEC, load);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		load = input.read("load", ApothecaryInjectorItem.InjectorLoad.CODEC).orElse(ApothecaryInjectorItem.InjectorLoad.DEFAULT);
		entityData.set(DATA_COLOR, load.colorRgb());
	}
}
