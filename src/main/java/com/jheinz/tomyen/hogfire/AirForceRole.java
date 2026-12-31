package com.jheinz.tomyen.hogfire;

import org.jspecify.annotations.Nullable;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.animal.camel.Camel;
import net.minecraft.world.entity.animal.chicken.Chicken;
import net.minecraft.world.entity.animal.chicken.ChickenSoundVariants;
import net.minecraft.world.entity.animal.cow.AbstractCow;
import net.minecraft.world.entity.animal.cow.CowSoundVariants;
import net.minecraft.world.entity.animal.cow.MushroomCow;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.animal.equine.Donkey;
import net.minecraft.world.entity.animal.equine.Llama;
import net.minecraft.world.entity.animal.equine.Mule;
import net.minecraft.world.entity.animal.goat.Goat;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.Ghast;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.monster.breeze.Breeze;

import com.jheinz.tomyen.boss.drake.AncientCinderDrake;
import com.jheinz.tomyen.boss.overlord.SkullcraneOverlord;
import com.jheinz.tomyen.crow.Crow;
import com.jheinz.tomyen.mobs.alien.ProbeDrone;
import com.jheinz.tomyen.mobs.fae.WillOWisp;
import com.jheinz.tomyen.mobs.machines.DroneHornet;
import com.jheinz.tomyen.skullcrane.Skullcrane;

/**
 * Aircraft roles in the Hogfire Air Force: each farm animal becomes a specialized flying war machine with its own
 * flight envelope, durability, silhouette, and signature armament.
 */
public enum AirForceRole {
	/** High-HP, wide-wingspan carpet bomber dropping whistling belly bombs. */
	COW_BOMBER(
			"cow_bomber",
			44.0, 6.0,
			1.15f, 1.40f, 1.28f, 0.80,
			0.036f, 0.036f, 0.0195f,
			0.38f, 0.32f, 0.34f,
			2.6f, 2.0f, 44.0f,
			2.4, 0.95, 1.15
	),
	/** Blazing acceleration, ultra-nimble interceptor firing twin air-to-air feathered dart cannons. */
	CHICKEN_INTERCEPTOR(
			"chicken_interceptor",
			20.0, 2.0,
			0.85f, 0.95f, 0.82f, 0.55,
			0.062f, 0.065f, 0.0175f,
			0.30f, 0.24f, 0.25f,
			6.2f, 4.5f, 75.0f,
			1.8, 0.72, 0.90
	),
	/** Heavy-armored gunship with twin spinning shoulder rotary miniguns and twin rear thrusters. */
	HORSE_GUNSHIP(
			"horse_gunship",
			52.0, 10.0,
			1.35f, 1.55f, 1.42f, 0.92,
			0.045f, 0.048f, 0.0180f,
			0.44f, 0.37f, 0.38f,
			3.3f, 2.5f, 55.0f,
			2.4, 1.12, 1.35
	),
	/** Agile all-purpose farm-animal rocket fighter (Sheep, Goat, Llama, Camel). */
	WOOL_FIGHTER(
			"wool_fighter",
			26.0, 3.0,
			0.95f, 1.25f, 1.12f, 0.72,
			0.044f, 0.046f, 0.0180f,
			0.40f, 0.34f, 0.36f,
			4.2f, 3.2f, 65.0f,
			2.0, 0.92, 1.00
	);

	public final String id;
	public final double maxHealth;
	public final double armor;
	public final float hitboxWidth;
	public final float hitboxHeight;
	public final float passengerY;
	public final double bodyCentre;
	public final float thrust;
	public final float afterburnerThrust;
	public final float drag;
	public final float stallSpeed;
	public final float faeStallSpeed;
	public final float takeoffSpeed;
	public final float turnRate;
	public final float pitchRate;
	public final float maxBank;
	public final double wingHalfSpan;
	public final double nozzleUp;
	public final double nozzleBack;

	AirForceRole(String id, double maxHealth, double armor, float hitboxWidth, float hitboxHeight, float passengerY,
			double bodyCentre, float thrust, float afterburnerThrust, float drag, float stallSpeed, float faeStallSpeed,
			float takeoffSpeed, float turnRate, float pitchRate, float maxBank, double wingHalfSpan, double nozzleUp,
			double nozzleBack) {
		this.id = id;
		this.maxHealth = maxHealth;
		this.armor = armor;
		this.hitboxWidth = hitboxWidth;
		this.hitboxHeight = hitboxHeight;
		this.passengerY = passengerY;
		this.bodyCentre = bodyCentre;
		this.thrust = thrust;
		this.afterburnerThrust = afterburnerThrust;
		this.drag = drag;
		this.stallSpeed = stallSpeed;
		this.faeStallSpeed = faeStallSpeed;
		this.takeoffSpeed = takeoffSpeed;
		this.turnRate = turnRate;
		this.pitchRate = pitchRate;
		this.maxBank = maxBank;
		this.wingHalfSpan = wingHalfSpan;
		this.nozzleUp = nozzleUp;
		this.nozzleBack = nozzleBack;
	}

	public static AirForceRole byOrdinal(int ordinal) {
		AirForceRole[] values = values();
		return ordinal >= 0 && ordinal < values.length ? values[ordinal] : COW_BOMBER;
	}

	public String translationKey() {
		return "entity.tomyen.air_force_craft." + id;
	}

	public String hudBadgeKey() {
		return "hud.tomyen.air_force." + id;
	}

	/** Maps a harnessable farm/rideable animal to its Air Force role, or null if unsupported (pigs remain Hogfires). */
	public static @Nullable AirForceRole fromAnimal(LivingEntity target) {
		if (target instanceof Pig || target instanceof Hogfire || target instanceof AirForceCraft) {
			return null;
		}
		if (target instanceof AbstractCow) {
			return COW_BOMBER;
		}
		if (target instanceof Chicken) {
			return CHICKEN_INTERCEPTOR;
		}
		if (target instanceof Llama) {
			return WOOL_FIGHTER;
		}
		if (target instanceof AbstractHorse) {
			return HORSE_GUNSHIP;
		}
		if (target instanceof Sheep || target instanceof Goat || target instanceof Camel) {
			return WOOL_FIGHTER;
		}
		return null;
	}

	/** Extracts a small visual/audio sub-variant index from the original animal before conversion. */
	public static int subVariantOf(LivingEntity target) {
		if (target instanceof MushroomCow) {
			return 1;
		}
		if (target instanceof Donkey) {
			return 1;
		}
		if (target instanceof Mule) {
			return 2;
		}
		if (target instanceof Goat) {
			return 1;
		}
		if (target instanceof Llama || target instanceof Camel) {
			return 2;
		}
		return 0;
	}

	public SoundEvent ambientSound(int subVariant) {
		return switch (this) {
			case COW_BOMBER -> SoundEvents.COW_SOUNDS.get(CowSoundVariants.SoundSet.CLASSIC).ambientSound().value();
			case CHICKEN_INTERCEPTOR -> SoundEvents.CHICKEN_SOUNDS.get(ChickenSoundVariants.SoundSet.CLASSIC).adultSounds().ambientSound().value();
			case HORSE_GUNSHIP -> subVariant == 1 ? SoundEvents.DONKEY_AMBIENT : SoundEvents.HORSE_AMBIENT;
			case WOOL_FIGHTER -> switch (subVariant) {
				case 1 -> SoundEvents.GOAT_AMBIENT;
				case 2 -> SoundEvents.LLAMA_AMBIENT;
				default -> SoundEvents.SHEEP_AMBIENT;
			};
		};
	}

	public SoundEvent hurtSound(int subVariant) {
		return switch (this) {
			case COW_BOMBER -> SoundEvents.COW_SOUNDS.get(CowSoundVariants.SoundSet.CLASSIC).hurtSound().value();
			case CHICKEN_INTERCEPTOR -> SoundEvents.CHICKEN_SOUNDS.get(ChickenSoundVariants.SoundSet.CLASSIC).adultSounds().hurtSound().value();
			case HORSE_GUNSHIP -> subVariant == 1 ? SoundEvents.DONKEY_HURT : SoundEvents.HORSE_HURT;
			case WOOL_FIGHTER -> switch (subVariant) {
				case 1 -> SoundEvents.GOAT_HURT;
				case 2 -> SoundEvents.LLAMA_HURT;
				default -> SoundEvents.SHEEP_HURT;
			};
		};
	}

	public SoundEvent deathSound(int subVariant) {
		return switch (this) {
			case COW_BOMBER -> SoundEvents.COW_SOUNDS.get(CowSoundVariants.SoundSet.CLASSIC).deathSound().value();
			case CHICKEN_INTERCEPTOR -> SoundEvents.CHICKEN_SOUNDS.get(ChickenSoundVariants.SoundSet.CLASSIC).adultSounds().deathSound().value();
			case HORSE_GUNSHIP -> subVariant == 1 ? SoundEvents.DONKEY_DEATH : SoundEvents.HORSE_DEATH;
			case WOOL_FIGHTER -> switch (subVariant) {
				case 1 -> SoundEvents.GOAT_DEATH;
				case 2 -> SoundEvents.LLAMA_DEATH;
				default -> SoundEvents.SHEEP_DEATH;
			};
		};
	}

	/** Whether a target qualifies for the Chicken Interceptor's +50% air-to-air bonus. */
	public static boolean isFlyingTarget(Entity target) {
		if (target instanceof Phantom || target instanceof Ghast || target instanceof Blaze
				|| target instanceof Vex || target instanceof Breeze || target instanceof EnderDragon
				|| target instanceof WitherBoss || target instanceof DroneHornet
				|| target instanceof Skullcrane || target instanceof SkullcraneOverlord
				|| target instanceof Crow || target instanceof ProbeDrone
				|| target instanceof AncientCinderDrake || target instanceof WillOWisp
				|| target instanceof Hogfire || target instanceof AirForceCraft) {
			return true;
		}
		if (target instanceof Mob mob && mob.getMoveControl() instanceof FlyingMoveControl) {
			return true;
		}
		if (target.isNoGravity()) {
			return true;
		}
		// Any living mob high in the air qualifies as an airborne contact.
		return target instanceof LivingEntity
				&& !target.onGround()
				&& !target.isInWater()
				&& target.level().isEmptyBlock(target.blockPosition().below())
				&& target.level().isEmptyBlock(target.blockPosition().below(2));
	}
}
