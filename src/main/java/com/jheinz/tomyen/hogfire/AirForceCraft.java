package com.jheinz.tomyen.hogfire;

import org.jspecify.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.ConversionParams;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.Ammo;
import com.jheinz.tomyen.ModItems;
import com.jheinz.tomyen.MyMod;
import com.jheinz.tomyen.fae.Fae;
import com.jheinz.tomyen.industry.Industry;
import com.jheinz.tomyen.minigun.MinigunState;
import com.jheinz.tomyen.minigun.RotaryGun;

/**
 * A Hogfire Air Force aircraft converted from any farm or rideable animal (Cow Carpet Bomber, Chicken Interceptor,
 * Horse Minigun Gunship, or Wool Fighter). Uses the exact same Hogfire flight harness -> wings -> rocket engine ->
 * optional gun mount progression, rocket fuel canisters, Fae Dust lightness, and pilot flight controls, while giving
 * each species its own flight model, sculpted geometry, and signature weapons!
 */
public class AirForceCraft extends PathfinderMob {
	private static final Identifier ADVANCEMENT_ID = MyMod.id("exploration/hogfire_air_force");

	private static final EntityDataAccessor<Integer> DATA_ROLE = SynchedEntityData.defineId(AirForceCraft.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_SUB_VARIANT = SynchedEntityData.defineId(AirForceCraft.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_GEAR = SynchedEntityData.defineId(AirForceCraft.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_FUEL = SynchedEntityData.defineId(AirForceCraft.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Float> DATA_THROTTLE = SynchedEntityData.defineId(AirForceCraft.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> DATA_AIRSPEED = SynchedEntityData.defineId(AirForceCraft.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> DATA_BANK = SynchedEntityData.defineId(AirForceCraft.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Boolean> DATA_AFTERBURNER = SynchedEntityData.defineId(AirForceCraft.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Boolean> DATA_GUN_MOUNT = SynchedEntityData.defineId(AirForceCraft.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Float> DATA_GUN_SPIN = SynchedEntityData.defineId(AirForceCraft.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> DATA_GUN_HEAT = SynchedEntityData.defineId(AirForceCraft.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Byte> DATA_GUN_FLAGS = SynchedEntityData.defineId(AirForceCraft.class, EntityDataSerializers.BYTE);
	private static final EntityDataAccessor<Integer> DATA_WEAPON_CD = SynchedEntityData.defineId(AirForceCraft.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_WEAPON_MAX_CD = SynchedEntityData.defineId(AirForceCraft.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_FAE = SynchedEntityData.defineId(AirForceCraft.class, EntityDataSerializers.INT);

	private static final double FLUTTER_SINK = 0.12;
	private static final float MOUNT_ARC = 22.0f;
	private static final float MINIGUN_SPREAD = 1.4f;
	private static final int BOMBER_COOLDOWN = 16;
	private static final int BOMBER_UPGRADED_COOLDOWN = 9;
	private static final int INTERCEPTOR_COOLDOWN = 4;
	private static final int INTERCEPTOR_UPGRADED_COOLDOWN = 3;

	/** Saved ID of the vanilla animal type so shearing off the harness restores the exact original animal. */
	private String originalEntityId = "minecraft:cow";
	private Hogfires.Controls controls = Hogfires.Controls.NEUTRAL;
	private int controlsAge;
	private float burnRemainder;
	private boolean wingSideToggle;

	/** Client-side smoothed bank and barrel rotation angle. */
	private float bankNow;
	private float bankO;
	private float barrelSpinAngle;
	private float barrelSpinAngleO;

	public AirForceCraft(EntityType<? extends AirForceCraft> type, Level level) {
		super(type, level);
		setPersistenceRequired();
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Mob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, 30.0)
				.add(Attributes.ARMOR, 4.0)
				.add(Attributes.MOVEMENT_SPEED, 0.24)
				.add(Attributes.STEP_HEIGHT, 1.0);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(1, new WaterAvoidingRandomStrollGoal(this, 0.9));
		goalSelector.addGoal(2, new LookAtPlayerGoal(this, Player.class, 6.0f));
		goalSelector.addGoal(3, new RandomLookAroundGoal(this));
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_ROLE, AirForceRole.COW_BOMBER.ordinal());
		builder.define(DATA_SUB_VARIANT, 0);
		builder.define(DATA_GEAR, Hogfire.HARNESS);
		builder.define(DATA_FUEL, 0);
		builder.define(DATA_THROTTLE, 0.0f);
		builder.define(DATA_AIRSPEED, 0.0f);
		builder.define(DATA_BANK, 0.0f);
		builder.define(DATA_AFTERBURNER, false);
		builder.define(DATA_GUN_MOUNT, false);
		builder.define(DATA_GUN_SPIN, 0.0f);
		builder.define(DATA_GUN_HEAT, 0.0f);
		builder.define(DATA_GUN_FLAGS, (byte) 0);
		builder.define(DATA_WEAPON_CD, 0);
		builder.define(DATA_WEAPON_MAX_CD, BOMBER_COOLDOWN);
		builder.define(DATA_FAE, 0);
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
		super.onSyncedDataUpdated(accessor);
		if (DATA_ROLE.equals(accessor)) {
			refreshDimensions();
		}
	}

	@Override
	protected EntityDimensions getDefaultDimensions(Pose pose) {
		AirForceRole r = role();
		return EntityDimensions.scalable(r.hitboxWidth, r.hitboxHeight);
	}

	@Override
	protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float scale) {
		return new Vec3(0.0, role().passengerY * scale, 0.0);
	}

	@Override
	protected Component getTypeName() {
		return Component.translatable(role().translationKey());
	}

	// --- Conversion -------------------------------------------------------------------------------------------

	/** Straps a flight harness onto a farm/rideable animal, turning it into a Hogfire Air Force aircraft. */
	public static @Nullable AirForceCraft harness(Mob animal, @Nullable Player player) {
		AirForceRole role = AirForceRole.fromAnimal(animal);
		if (role == null) {
			return null;
		}
		int subVariant = AirForceRole.subVariantOf(animal);
		Identifier origId = BuiltInRegistries.ENTITY_TYPE.getKey(animal.getType());

		AirForceCraft craft = animal.convertTo(Hogfires.AIR_FORCE_CRAFT, ConversionParams.single(animal, true, true), converted -> {
			converted.configureRole(role, subVariant, origId.toString());
		});
		if (craft != null) {
			craft.playSound(SoundEvents.ARMOR_EQUIP_LEATHER.value(), 1.0f, 1.0f);
			craft.playSound(role.ambientSound(subVariant), 1.0f, 1.25f);
			if (player instanceof ServerPlayer sp) {
				grantAdvancement(sp);
			}
		}
		return craft;
	}

	private void configureRole(AirForceRole role, int subVariant, String origId) {
		entityData.set(DATA_ROLE, role.ordinal());
		entityData.set(DATA_SUB_VARIANT, subVariant);
		this.originalEntityId = origId;
		applyRoleAttributes(role, true);
		refreshDimensions();
	}

	private void applyRoleAttributes(AirForceRole role, boolean healToFull) {
		AttributeInstance hp = getAttribute(Attributes.MAX_HEALTH);
		if (hp != null) {
			hp.setBaseValue(role.maxHealth);
			if (healToFull || getHealth() > role.maxHealth) {
				setHealth((float) role.maxHealth);
			}
		}
		AttributeInstance armor = getAttribute(Attributes.ARMOR);
		if (armor != null) {
			armor.setBaseValue(role.armor);
		}
	}

	private static void grantAdvancement(ServerPlayer player) {
		if (player.level() instanceof ServerLevel serverLevel) {
			AdvancementHolder holder = serverLevel.getServer().getAdvancements().get(ADVANCEMENT_ID);
			if (holder != null) {
				player.getAdvancements().award(holder, "fly_air_force");
			}
		}
	}

	// --- Role & Gear ------------------------------------------------------------------------------------------

	public AirForceRole role() {
		return AirForceRole.byOrdinal(entityData.get(DATA_ROLE));
	}

	public int subVariant() {
		return entityData.get(DATA_SUB_VARIANT);
	}

	public int gear() {
		return entityData.get(DATA_GEAR);
	}

	public boolean hasWings() {
		return gear() >= Hogfire.WINGS;
	}

	public boolean hasEngine() {
		return gear() >= Hogfire.ENGINE;
	}

	private void setGear(int gear) {
		entityData.set(DATA_GEAR, gear);
	}

	private static Item gearItem(int stage) {
		return switch (stage) {
			case Hogfire.ENGINE -> Hogfires.ROCKET_ENGINE;
			case Hogfire.WINGS -> Hogfires.PIG_WINGS;
			default -> Hogfires.PIG_FLIGHT_HARNESS;
		};
	}

	private InteractionResult fit(Player player, ItemStack stack, HogfireGearItem item) {
		if (item.stage() != gear() + 1) {
			if (!level().isClientSide()) {
				String key = item.stage() <= gear() ? "entity.tomyen.hogfire.already_fitted" : "entity.tomyen.hogfire.wings_first";
				player.sendOverlayMessage(Component.translatable(key).withStyle(ChatFormatting.RED));
			}
			return InteractionResult.FAIL;
		}
		if (!level().isClientSide()) {
			setGear(item.stage());
			stack.consume(1, player);
			playSound(item.stage() == Hogfire.ENGINE ? SoundEvents.ANVIL_PLACE : SoundEvents.ARMOR_EQUIP_ELYTRA.value(), 0.8f, 1.2f);
			playSound(role().ambientSound(subVariant()), 1.0f, 1.4f);
		}
		return InteractionResult.SUCCESS;
	}

	@SuppressWarnings("unchecked")
	private InteractionResult unfit(Player player, ItemStack shears, InteractionHand hand) {
		if (level() instanceof ServerLevel serverLevel && hasGunMount()) {
			spawnAtLocation(serverLevel, new ItemStack(Hogfires.GUN_MOUNT), 0.5f);
			shears.hurtAndBreak(1, player, hand.asEquipmentSlot());
			playSound(SoundEvents.SHEEP_SHEAR, 1.0f, 1.0f);
			setGunMount(false);
			if (!usesRotaryMinigun()) {
				setGunState(MinigunState.IDLE);
			}
			return InteractionResult.SUCCESS;
		}
		if (level() instanceof ServerLevel serverLevel) {
			int gear = gear();
			spawnAtLocation(serverLevel, new ItemStack(gearItem(gear)), 0.5f);
			shears.hurtAndBreak(1, player, hand.asEquipmentSlot());
			playSound(SoundEvents.SHEEP_SHEAR, 1.0f, 1.0f);
			if (gear == Hogfire.HARNESS) {
				Identifier parsed = Identifier.tryParse(originalEntityId);
				EntityType<?> origType = parsed != null && BuiltInRegistries.ENTITY_TYPE.containsKey(parsed)
						? BuiltInRegistries.ENTITY_TYPE.getValue(parsed)
						: null;
				if (origType != null) {
					try {
						EntityType<? extends Mob> mobType = (EntityType<? extends Mob>) origType;
						Mob reverted = convertTo(mobType, ConversionParams.single(this, true, true), converted -> {});
						if (reverted != null) {
							return InteractionResult.SUCCESS;
						}
					} catch (ClassCastException ignored) {
						// Fallback below if entity type wasn't a Mob
					}
				}
				setGear(Hogfire.HARNESS);
			} else {
				setGear(gear - 1);
				if (gear == Hogfire.ENGINE) {
					setFuel(0);
					setThrottle(0.0f);
					setGunState(MinigunState.IDLE);
				}
			}
		}
		return InteractionResult.SUCCESS;
	}

	// --- Armament ---------------------------------------------------------------------------------------------

	public boolean hasGunMount() {
		return entityData.get(DATA_GUN_MOUNT);
	}

	private void setGunMount(boolean mounted) {
		entityData.set(DATA_GUN_MOUNT, mounted);
	}

	/** Whether this aircraft has an active weapon bound to the Attack key while piloted. */
	public boolean canFireWeapon() {
		if (!hasEngine()) {
			return false;
		}
		return switch (role()) {
			case COW_BOMBER, CHICKEN_INTERCEPTOR, HORSE_GUNSHIP -> true;
			case WOOL_FIGHTER -> hasGunMount();
		};
	}

	/** Whether this aircraft uses the rotary minigun spin/heat audio & HUD state. */
	public boolean usesRotaryMinigun() {
		return hasEngine() && (role() == AirForceRole.HORSE_GUNSHIP || (role() == AirForceRole.WOOL_FIGHTER && hasGunMount()));
	}

	public MinigunState gunState() {
		byte flags = entityData.get(DATA_GUN_FLAGS);
		return new MinigunState(entityData.get(DATA_GUN_SPIN), entityData.get(DATA_GUN_HEAT), (flags & 1) != 0, (flags & 2) != 0);
	}

	private void setGunState(MinigunState state) {
		entityData.set(DATA_GUN_SPIN, state.spin());
		entityData.set(DATA_GUN_HEAT, state.heat());
		entityData.set(DATA_GUN_FLAGS, (byte) ((state.overheated() ? 1 : 0) | (state.firing() ? 2 : 0)));
	}

	public int weaponCooldown() {
		return entityData.get(DATA_WEAPON_CD);
	}

	public int weaponMaxCooldown() {
		return Math.max(1, entityData.get(DATA_WEAPON_MAX_CD));
	}

	private InteractionResult fitGun(Player player, ItemStack mount) {
		if (hasGunMount()) {
			if (!level().isClientSide()) {
				player.sendOverlayMessage(Component.translatable("entity.tomyen.hogfire.gun_already_fitted").withStyle(ChatFormatting.RED));
			}
			return InteractionResult.FAIL;
		}
		if (!level().isClientSide()) {
			setGunMount(true);
			mount.consume(1, player);
			playSound(SoundEvents.ANVIL_PLACE, 0.6f, 1.4f);
			playSound(SoundEvents.ARMOR_EQUIP_IRON.value(), 1.0f, 0.9f);
		}
		return InteractionResult.SUCCESS;
	}

	private void tickWeapons(ServerLevel serverLevel) {
		int cd = weaponCooldown();
		if (cd > 0) {
			entityData.set(DATA_WEAPON_CD, cd - 1);
		}
		Player pilot = pilot();
		boolean trigger = pilot != null && controls().fire() && canFireWeapon();

		switch (role()) {
			case COW_BOMBER -> tickCowBomber(serverLevel, pilot, trigger);
			case CHICKEN_INTERCEPTOR -> tickChickenInterceptor(serverLevel, pilot, trigger);
			case HORSE_GUNSHIP -> tickHorseGunship(serverLevel, pilot, trigger);
			case WOOL_FIGHTER -> tickWoolFighterGun(serverLevel, pilot, trigger);
		}
	}

	private void tickCowBomber(ServerLevel serverLevel, @Nullable Player pilot, boolean trigger) {
		if (!trigger || pilot == null || weaponCooldown() > 0) {
			return;
		}
		boolean upgraded = hasGunMount();
		int maxCd = upgraded ? BOMBER_UPGRADED_COOLDOWN : BOMBER_COOLDOWN;
		entityData.set(DATA_WEAPON_CD, maxCd);
		entityData.set(DATA_WEAPON_MAX_CD, maxCd);

		Vec3 belly = HogfireFlight.point(this, 0.0, 0.15, -0.05);
		Vec3 vel = getDeltaMovement().scale(0.65).add(0.0, -0.18, 0.0);
		AirForceBombEntity bomb = new AirForceBombEntity(serverLevel, pilot, belly, vel, upgraded);
		serverLevel.addFreshEntity(bomb);
		serverLevel.sendParticles(ParticleTypes.SMOKE, belly.x, belly.y, belly.z, 5, 0.18, 0.1, 0.18, 0.02);
		playSound(SoundEvents.IRON_TRAPDOOR_OPEN, 0.9f, 0.85f);
	}

	private void tickChickenInterceptor(ServerLevel serverLevel, @Nullable Player pilot, boolean trigger) {
		if (!trigger || pilot == null || weaponCooldown() > 0) {
			if (gunState().firing()) {
				setGunState(MinigunState.IDLE);
			}
			return;
		}
		boolean upgraded = hasGunMount();
		int maxCd = upgraded ? INTERCEPTOR_UPGRADED_COOLDOWN : INTERCEPTOR_COOLDOWN;
		entityData.set(DATA_WEAPON_CD, maxCd);
		entityData.set(DATA_WEAPON_MAX_CD, maxCd);

		Hogfires.Controls ctrl = controls();
		Vec3 heading = Vec3.directionFromRotation(getXRot(), getYRot());
		Vec3 aim = RotaryGun.within(heading, Vec3.directionFromRotation(ctrl.pitch(), ctrl.yaw()), MOUNT_ARC);

		// Twin brass wing-mounted dart cannons!
		if (upgraded) {
			fireWingDart(serverLevel, pilot, -0.78, aim, true);
			fireWingDart(serverLevel, pilot, 0.78, aim, true);
		} else {
			wingSideToggle = !wingSideToggle;
			fireWingDart(serverLevel, pilot, wingSideToggle ? 0.78 : -0.78, aim, false);
		}
		playSound(SoundEvents.CROSSBOW_SHOOT, 0.85f, 1.55f + getRandom().nextFloat() * 0.25f);
		setGunState(new MinigunState(1.0f, 0.0f, false, true));
	}

	private void fireWingDart(ServerLevel serverLevel, Player pilot, double sideOffset, Vec3 aim, boolean upgraded) {
		Vec3 muzzle = HogfireFlight.point(this, sideOffset, 0.45, 0.55);
		Vec3 dir = RotaryGun.stray(aim, 0.8f, getRandom());
		Vec3 vel = dir.scale(3.15).add(getDeltaMovement().scale(0.35));
		InterceptorBoltEntity bolt = new InterceptorBoltEntity(serverLevel, pilot, muzzle, vel, upgraded);
		serverLevel.addFreshEntity(bolt);
		serverLevel.sendParticles(ParticleTypes.CRIT, muzzle.x, muzzle.y, muzzle.z, 2, 0.04, 0.04, 0.04, 0.05);
	}

	private void tickHorseGunship(ServerLevel serverLevel, @Nullable Player pilot, boolean trigger) {
		MinigunState before = gunState();
		if (!trigger && before.equals(MinigunState.IDLE)) {
			return;
		}
		float spinUpRate = hasGunMount() ? 1.5f : 1.0f;
		MinigunState next = RotaryGun.tick(before, trigger, spinUpRate, () -> fireTwinMiniguns(serverLevel, pilot));
		if (next.overheated() && !before.overheated()) {
			playSound(SoundEvents.FIRE_EXTINGUISH, 0.9f, 0.7f);
			if (pilot != null) {
				pilot.sendOverlayMessage(Component.translatable("item.tomyen.minigun.overheated").withStyle(ChatFormatting.RED));
			}
		}
		setGunState(next);
	}

	private boolean fireTwinMiniguns(ServerLevel serverLevel, @Nullable Player pilot) {
		if (pilot == null) {
			return false;
		}
		Ammo carried = RotaryGun.takeRound(pilot);
		Ammo round;
		if (carried != null) {
			float boost = hasGunMount() ? 1.25f : 1.0f;
			round = new Ammo(carried.item(), carried.damage() * boost, carried.damageType(), carried.color(), carried.pierce(), carried.burnSeconds());
		} else {
			// Built-in brass gunship rounds when pilot has no 5.56 in survival
			Ammo base = ModItems.AMMO_556.getFirst();
			float mult = hasGunMount() ? 0.95f : 0.75f;
			round = new Ammo(base.item(), base.damage() * mult, base.damageType(), base.color(), base.pierce(), base.burnSeconds());
		}

		Hogfires.Controls ctrl = controls();
		Vec3 heading = Vec3.directionFromRotation(getXRot(), getYRot());
		Vec3 aim = RotaryGun.within(heading, Vec3.directionFromRotation(ctrl.pitch(), ctrl.yaw()), MOUNT_ARC);

		// Twin shoulder-mounted rotary miniguns firing blazing twin tracer streams!
		for (int side = -1; side <= 1; side += 2) {
			Vec3 muzzle = HogfireFlight.point(this, side * 0.68, 1.02, 1.12);
			Vec3 dir = RotaryGun.stray(aim, MINIGUN_SPREAD, getRandom());
			RotaryGun.shoot(serverLevel, pilot, muzzle, dir, muzzle, round, this);

			// Brass shell ejection & muzzle spark bursts
			if (serverLevel.getGameTime() % 2 == 0) {
				Vec3 breech = HogfireFlight.point(this, side * 0.68, 1.00, 0.35);
				serverLevel.sendParticles(ParticleTypes.CRIT, breech.x, breech.y, breech.z, 1, 0.08, 0.06, 0.08, 0.09);
			}
		}
		return true;
	}

	private void tickWoolFighterGun(ServerLevel serverLevel, @Nullable Player pilot, boolean trigger) {
		if (!hasGunMount()) {
			if (!gunState().equals(MinigunState.IDLE)) {
				setGunState(MinigunState.IDLE);
			}
			return;
		}
		MinigunState before = gunState();
		if (!trigger && before.equals(MinigunState.IDLE)) {
			return;
		}
		boolean[] dry = {false};
		MinigunState next = RotaryGun.tick(before, trigger, 1.0f, () -> {
			if (pilot == null) {
				return false;
			}
			Ammo round = RotaryGun.takeRound(pilot);
			if (round == null) {
				dry[0] = true;
				return false;
			}
			Hogfires.Controls ctrl = controls();
			Vec3 heading = Vec3.directionFromRotation(getXRot(), getYRot());
			Vec3 aim = RotaryGun.within(heading, Vec3.directionFromRotation(ctrl.pitch(), ctrl.yaw()), MOUNT_ARC);
			Vec3 muzzle = HogfireFlight.point(this, 0.0, 1.25, 1.0);
			RotaryGun.shoot(serverLevel, pilot, muzzle, RotaryGun.stray(aim, 1.2f, getRandom()), muzzle, round, this);
			return true;
		});
		if (dry[0] && pilot != null && serverLevel.getGameTime() % 6 == 0) {
			playSound(SoundEvents.DISPENSER_FAIL, 0.5f, 1.4f);
			pilot.sendOverlayMessage(Component.translatable("item.tomyen.minigun.no_ammo").withStyle(ChatFormatting.RED));
		}
		if (next.overheated() && !before.overheated()) {
			playSound(SoundEvents.FIRE_EXTINGUISH, 0.8f, 0.7f);
			if (pilot != null) {
				pilot.sendOverlayMessage(Component.translatable("item.tomyen.minigun.overheated").withStyle(ChatFormatting.RED));
			}
		}
		setGunState(next);
	}

	// --- Fae Dust & Fuel --------------------------------------------------------------------------------------

	public int faeTicks() {
		return entityData.get(DATA_FAE);
	}

	private void setFaeTicks(int ticks) {
		entityData.set(DATA_FAE, Mth.clamp(ticks, 0, Hogfire.MAX_FAE_TICKS));
	}

	public boolean faeLight() {
		return faeTicks() > 0;
	}

	private InteractionResult dust(Player player, ItemStack dust) {
		if (faeTicks() + Hogfire.FAE_TICKS_PER_DUST > Hogfire.MAX_FAE_TICKS) {
			if (!level().isClientSide()) {
				player.sendOverlayMessage(Component.translatable("entity.tomyen.hogfire.fae_full").withStyle(ChatFormatting.LIGHT_PURPLE));
			}
			return InteractionResult.FAIL;
		}
		if (level() instanceof ServerLevel serverLevel) {
			setFaeTicks(faeTicks() + Hogfire.FAE_TICKS_PER_DUST);
			dust.consume(1, player);
			serverLevel.sendParticles(Fae.SPARKLE, getX(), getY() + 0.8, getZ(), 30, 0.6, 0.5, 0.6, 0.02);
			playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.0f, 1.4f);
			playSound(role().ambientSound(subVariant()), 1.0f, 1.7f);
			int minutes = Mth.ceil(faeTicks() / 1200.0f);
			player.sendOverlayMessage(Component.translatable("entity.tomyen.hogfire.fae_light", minutes).withStyle(ChatFormatting.LIGHT_PURPLE));
		}
		return InteractionResult.SUCCESS;
	}

	public int fuel() {
		return entityData.get(DATA_FUEL);
	}

	void setFuel(int fuel) {
		entityData.set(DATA_FUEL, Mth.clamp(fuel, 0, HogfireFlight.MAX_FUEL));
	}

	void burn(float rate) {
		burnRemainder += rate;
		int whole = (int) burnRemainder;
		if (whole > 0) {
			burnRemainder -= whole;
			setFuel(fuel() - whole);
		}
	}

	public float throttle() {
		return entityData.get(DATA_THROTTLE);
	}

	void setThrottle(float throttle) {
		entityData.set(DATA_THROTTLE, Mth.clamp(throttle, 0.0f, 1.0f));
	}

	public float airspeed() {
		return entityData.get(DATA_AIRSPEED);
	}

	void setAirspeed(float airspeed) {
		entityData.set(DATA_AIRSPEED, airspeed);
	}

	public float bank() {
		return entityData.get(DATA_BANK);
	}

	void setBank(float bank) {
		entityData.set(DATA_BANK, bank);
	}

	public float bank(float partialTicks) {
		return Mth.lerp(partialTicks, bankO, bankNow);
	}

	public float barrelAngle(float partialTicks) {
		return Mth.lerp(partialTicks, barrelSpinAngleO, barrelSpinAngle);
	}

	public boolean afterburner() {
		return entityData.get(DATA_AFTERBURNER);
	}

	void setAfterburner(boolean afterburner) {
		entityData.set(DATA_AFTERBURNER, afterburner);
	}

	public boolean engineRunning() {
		return hasEngine() && fuel() > 0 && throttle() > 0.0f;
	}

	public void setControls(Hogfires.Controls controls) {
		this.controls = controls;
		controlsAge = 0;
	}

	Hogfires.Controls controls() {
		if (controlsAge > HogfireFlight.CONTROLS_TIMEOUT) {
			return new Hogfires.Controls(controls.yaw(), controls.pitch(), false, false, false, false);
		}
		return controls;
	}

	public @Nullable Player pilot() {
		return hasEngine() && getFirstPassenger() instanceof Player player ? player : null;
	}

	SoundEvent calloutSound() {
		return role().ambientSound(subVariant());
	}

	@Override
	protected @Nullable SoundEvent getAmbientSound() {
		return role().ambientSound(subVariant());
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return role().hurtSound(subVariant());
	}

	@Override
	protected SoundEvent getDeathSound() {
		return role().deathSound(subVariant());
	}

	// --- Interaction ------------------------------------------------------------------------------------------

	@Override
	public InteractionResult mobInteract(Player player, InteractionHand hand) {
		ItemStack held = player.getItemInHand(hand);
		if (isVehicle()) {
			return InteractionResult.PASS;
		}
		if (held.is(Items.SHEARS)) {
			return unfit(player, held, hand);
		}
		if (held.is(Hogfires.GUN_MOUNT)) {
			return fitGun(player, held);
		}
		if (held.is(Fae.FAE_DUST)) {
			return dust(player, held);
		}
		if (held.getItem() instanceof HogfireGearItem item) {
			return fit(player, held, item);
		}
		if (held.is(Industry.ROCKET_FUEL_CANISTER)) {
			return refuel(player, held, hand);
		}
		if (hasEngine() && !player.isSecondaryUseActive()) {
			if (fuel() <= 0) {
				if (!level().isClientSide()) {
					player.sendOverlayMessage(Component.translatable("entity.tomyen.hogfire.no_fuel").withStyle(ChatFormatting.RED));
				}
				return InteractionResult.FAIL;
			}
			if (!level().isClientSide()) {
				setControls(new Hogfires.Controls(getYRot(), 0.0f, false, false, false, false));
				player.startRiding(this);
				playSound(calloutSound(), 1.0f, 1.3f);
				if (player instanceof ServerPlayer sp) {
					grantAdvancement(sp);
				}
			}
			return InteractionResult.SUCCESS;
		}
		return super.mobInteract(player, hand);
	}

	private InteractionResult refuel(Player player, ItemStack canister, InteractionHand hand) {
		if (!hasEngine() || fuel() + HogfireFlight.FUEL_PER_CANISTER > HogfireFlight.MAX_FUEL) {
			if (!level().isClientSide()) {
				player.sendOverlayMessage(Component.translatable(hasEngine() ? "entity.tomyen.hogfire.tank_full" : "entity.tomyen.hogfire.engine_first")
						.withStyle(ChatFormatting.RED));
			}
			return InteractionResult.FAIL;
		}
		if (!level().isClientSide()) {
			setFuel(fuel() + HogfireFlight.FUEL_PER_CANISTER);
			player.setItemInHand(hand, ItemUtils.createFilledResult(canister, player, new ItemStack(Industry.EMPTY_CANISTER)));
			playSound(SoundEvents.BUCKET_EMPTY_LAVA, 1.0f, 1.3f);
		}
		return InteractionResult.SUCCESS;
	}

	// --- Movement & Tick --------------------------------------------------------------------------------------

	@Override
	public @Nullable LivingEntity getControllingPassenger() {
		return null;
	}

	@Override
	protected boolean isImmobile() {
		return super.isImmobile() || pilot() != null;
	}

	@Override
	public void travel(Vec3 input) {
		Player pilot = pilot();
		if (pilot != null && isAlive()) {
			HogfireFlight.flyAirForce(this, pilot);
			return;
		}
		if (airspeed() > 0.0f) {
			setAirspeed(0.0f);
			setThrottle(0.0f);
			setAfterburner(false);
		}
		super.travel(input);
		if (hasWings() && !onGround() && !isInWater() && getDeltaMovement().y < -FLUTTER_SINK) {
			setDeltaMovement(getDeltaMovement().multiply(1.0, 0.0, 1.0).add(0.0, -FLUTTER_SINK, 0.0));
			resetFallDistance();
		}
	}

	@Override
	public void tick() {
		super.tick();
		if (pilot() != null) {
			yBodyRot = getYRot();
			yHeadRot = getYRot();
		}
		if (level().isClientSide()) {
			bankO = bankNow;
			bankNow = Mth.approach(bankNow, bank(), 8.0f);
			barrelSpinAngleO = barrelSpinAngle;
			barrelSpinAngle = (barrelSpinAngle + gunState().spin() * 0.85f) % Mth.TWO_PI;
			HogfireFlight.effects(this);
		} else {
			controlsAge++;
			if (bank() != 0.0f && pilot() == null) {
				setBank(Mth.approach(bank(), 0.0f, 4.0f));
			}
			if (level() instanceof ServerLevel serverLevel) {
				tickWeapons(serverLevel);
			}
			if (faeTicks() > 0) {
				setFaeTicks(faeTicks() - 1);
			}
		}
	}

	@Override
	public boolean causeFallDamage(double fallDistance, float damageModifier, DamageSource damageSource) {
		return !hasWings() && super.causeFallDamage(fallDistance, damageModifier, damageSource);
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		if (source.getEntity() != null && hasPassenger(source.getEntity())) {
			return false;
		}
		if (source.getDirectEntity() instanceof AirForceBombEntity || source.getDirectEntity() instanceof InterceptorBoltEntity) {
			Entity owner = source.getEntity();
			if (owner != null && hasPassenger(owner)) {
				return false;
			}
		}
		return super.hurtServer(level, source, damage);
	}

	@Override
	protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean killedByPlayer) {
		super.dropCustomDeathLoot(level, source, killedByPlayer);
		for (int stage = Hogfire.HARNESS; stage <= gear(); stage++) {
			spawnAtLocation(level, gearItem(stage));
		}
		if (hasGunMount()) {
			spawnAtLocation(level, Hogfires.GUN_MOUNT);
		}
	}

	@Override
	public boolean canAddPassenger(Entity passenger) {
		return !isVehicle() && hasEngine();
	}

	// --- Saving -----------------------------------------------------------------------------------------------

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putInt("role", role().ordinal());
		output.putInt("sub_variant", subVariant());
		output.putString("original_entity", originalEntityId);
		output.putInt("gear", gear());
		output.putInt("fuel", fuel());
		output.putFloat("throttle", throttle());
		output.putBoolean("gun_mount", hasGunMount());
		output.putInt("fae_ticks", faeTicks());
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		AirForceRole role = AirForceRole.byOrdinal(input.getIntOr("role", 0));
		entityData.set(DATA_ROLE, role.ordinal());
		entityData.set(DATA_SUB_VARIANT, input.getIntOr("sub_variant", 0));
		originalEntityId = input.getStringOr("original_entity", "minecraft:cow");
		setGear(Mth.clamp(input.getIntOr("gear", Hogfire.HARNESS), Hogfire.HARNESS, Hogfire.ENGINE));
		setFuel(input.getIntOr("fuel", 0));
		setThrottle(input.getFloatOr("throttle", 0.0f));
		setGunMount(input.getBooleanOr("gun_mount", false));
		setFaeTicks(input.getIntOr("fae_ticks", 0));
		applyRoleAttributes(role, false);
		refreshDimensions();
	}
}
