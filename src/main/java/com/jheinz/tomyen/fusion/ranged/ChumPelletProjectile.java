package com.jheinz.tomyen.fusion.ranged;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.fishgun.FishGuns;

/**
 * Slippery chum-fish shotgun pellet launched in 6-pellet bursts by {@link ChumCannonItem}. Deals heavy close-range
 * spread damage (clearing brief i-frames so pellets stack cleanly), shoves mobs back, coats them in slippery chum
 * slowness, and delivers bonus wet fish-slap crits!
 */
public class ChumPelletProjectile extends ThrowableItemProjectile {
	private static final float PELLET_DAMAGE = 3.2f;
	private static final float CRIT_SLAP_BONUS = 4.0f;
	private static final int MAX_LIFETIME = 28;
	private static final DustParticleOptions CHUM_SPLASH = new DustParticleOptions(0x4CA69A, 0.95f);
	private static final Item[] BONUS_FISH = { Items.COD, Items.SALMON, Items.TROPICAL_FISH };

	private boolean critPellet;

	public ChumPelletProjectile(EntityType<? extends ChumPelletProjectile> type, Level level) {
		super(type, level);
	}

	public ChumPelletProjectile(Level level, LivingEntity shooter, Vec3 pos, boolean critPellet) {
		super(RangedFusions.CHUM_PELLET, pos.x, pos.y, pos.z, level, new ItemStack(Items.COD));
		setOwner(shooter);
		this.critPellet = critPellet;
	}

	public void launch(Vec3 velocity) {
		setDeltaMovement(velocity);
		updateRotation();
		xRotO = getXRot();
		yRotO = getYRot();
	}

	@Override
	protected Item getDefaultItem() {
		return Items.COD;
	}

	@Override
	protected double getDefaultGravity() {
		return 0.032;
	}

	@Override
	protected boolean canHitEntity(Entity entity) {
		return entity != getOwner() && !(entity instanceof ChumPelletProjectile) && super.canHitEntity(entity);
	}

	@Override
	public void tick() {
		super.tick();
		if (isRemoved()) {
			return;
		}
		if (level().isClientSide()) {
			if (tickCount % 2 == 0) {
				level().addParticle(ParticleTypes.SPLASH, getX(), getY(), getZ(), 0.0, 0.02, 0.0);
			}
			return;
		}
		if (tickCount > MAX_LIFETIME) {
			discard();
		}
	}

	@Override
	protected void onHitEntity(EntityHitResult hit) {
		super.onHitEntity(hit);
		if (!(level() instanceof ServerLevel serverLevel)) {
			return;
		}
		Entity target = hit.getEntity();
		Entity owner = getOwner();
		if (target instanceof LivingEntity living && !RangedFusions.canDamage(owner, living)) {
			discard();
			return;
		}
		boolean aliveBefore = target.isAlive();
		float dmg = PELLET_DAMAGE + (critPellet ? CRIT_SLAP_BONUS : 0.0f);
		DamageSource src = new DamageSource(
				serverLevel.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(FishGuns.FISH_GUN_DAMAGE),
				this, owner);

		// Clear i-frames so multi-pellet close-range blasts feel chunky and rewarding
		target.setInvulnerableTime(0);
		boolean hurt = target.hurtServer(serverLevel, src, dmg);

		Vec3 at = hit.getLocation();
		if (hurt && target instanceof LivingEntity living) {
			// Slippery chum slowness & scent coating
			living.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 80, 1));
			Vec3 push = getDeltaMovement();
			Vec3 flat = new Vec3(push.x, 0.0, push.z);
			if (flat.lengthSqr() > 1.0e-4) {
				flat = flat.normalize().scale(critPellet ? 0.36 : 0.16);
				living.push(flat.x, critPellet ? 0.16 : 0.06, flat.z);
				living.needsSync = true;
			}
			if (critPellet) {
				serverLevel.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 8, 0.2, 0.2, 0.2, 0.18);
				serverLevel.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, Items.SALMON),
						at.x, at.y, at.z, 10, 0.22, 0.22, 0.22, 0.14);
				serverLevel.playSound(null, at.x, at.y, at.z, FishGuns.FISH_SPLAT, SoundSource.PLAYERS, 0.95f, 1.1f);
				// Bonus raw fish drop on crit kill!
				if (aliveBefore && !living.isAlive() && serverLevel.getRandom().nextFloat() < 0.45f) {
					Item fish = BONUS_FISH[serverLevel.getRandom().nextInt(BONUS_FISH.length)];
					ItemEntity drop = new ItemEntity(serverLevel, at.x, at.y, at.z, new ItemStack(fish));
					serverLevel.addFreshEntity(drop);
				}
			}
		}

		serverLevel.sendParticles(ParticleTypes.SPLASH, at.x, at.y, at.z, 8, 0.16, 0.16, 0.16, 0.15);
		serverLevel.sendParticles(CHUM_SPLASH, at.x, at.y, at.z, 5, 0.16, 0.16, 0.16, 0.03);
		serverLevel.playSound(null, at.x, at.y, at.z, SoundEvents.COD_FLOP, SoundSource.PLAYERS, 0.45f,
				0.9f + serverLevel.getRandom().nextFloat() * 0.35f);
		discard();
	}

	@Override
	protected void onHitBlock(BlockHitResult hit) {
		super.onHitBlock(hit);
		if (level() instanceof ServerLevel serverLevel) {
			Vec3 at = hit.getLocation();
			serverLevel.sendParticles(ParticleTypes.SPLASH, at.x, at.y, at.z, 6, 0.12, 0.12, 0.12, 0.1);
			serverLevel.sendParticles(CHUM_SPLASH, at.x, at.y, at.z, 3, 0.1, 0.1, 0.1, 0.02);
			serverLevel.playSound(null, at.x, at.y, at.z, SoundEvents.SLIME_SQUISH_SMALL, SoundSource.PLAYERS, 0.35f, 1.25f);
		}
		discard();
	}
}
