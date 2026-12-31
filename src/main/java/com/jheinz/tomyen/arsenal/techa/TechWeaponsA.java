package com.jheinz.tomyen.arsenal.techa;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.ModCreativeTabs;
import com.jheinz.tomyen.MyMod;
import com.jheinz.tomyen.froststeel.Froststeel;
import com.jheinz.tomyen.industry.Industry;

/**
 * Weird Ranged & Tech Weapons (Part A):
 * <ul>
 * <li>{@link #CRYO_FOAM_CANNON} — Pressurized freeze-foam sprayer that locks targets in {@link #CRYO_FROZEN}; any
 * follow-up attack shatters the ice for 2.5× burst damage + ice-shard AoE.</li>
 * <li>{@link #ANCHOR_CANNON} — Heavy barbed ship-anchor launcher that pins mobs and fliers to the ground for 4s
 * ({@link #ANCHORED}).</li>
 * <li>{@link #SMART_LOCK_SWARM_POD} — Multi-target radar lock-on box launcher (up to 6 targets) firing a curving salvo
 * of homing micro-missiles on release.</li>
 * <li>{@link #TESLA_ARC_WELDER} — Continuous crackling lightning beam chaining up to 3 nearby targets (+50% damage and
 * extended chain range vs wet, rain, or metal/machine mobs).</li>
 * <li>{@link #BASS_CANNON} — Upgraded brass resonance horn unleashing a concussive sonic cone that reflects incoming
 * projectiles back at attackers and blasts enemies flying.</li>
 * </ul>
 */
public final class TechWeaponsA {
	public static final Holder<MobEffect> CRYO_FROZEN = Registry.registerForHolder(
			BuiltInRegistries.MOB_EFFECT, MyMod.id("cryo_frozen"), new CryoFrozenEffect());

	public static final Holder<MobEffect> ANCHORED = Registry.registerForHolder(
			BuiltInRegistries.MOB_EFFECT, MyMod.id("anchored"), new AnchoredEffect());

	public static final EntityType<CryoFoamEntity> CRYO_FOAM = registerEntity("cryo_foam",
			EntityType.Builder.<CryoFoamEntity>of(CryoFoamEntity::new, MobCategory.MISC)
					.noLootTable()
					.sized(0.35f, 0.35f)
					.clientTrackingRange(6)
					.updateInterval(2));

	public static final EntityType<AnchorProjectileEntity> ANCHOR_PROJECTILE = registerEntity("anchor_projectile",
			EntityType.Builder.<AnchorProjectileEntity>of(AnchorProjectileEntity::new, MobCategory.MISC)
					.noLootTable()
					.sized(0.65f, 0.65f)
					.clientTrackingRange(8)
					.updateInterval(2));

	public static final EntityType<SwarmMissileEntity> SWARM_MISSILE = registerEntity("swarm_missile",
			EntityType.Builder.<SwarmMissileEntity>of(SwarmMissileEntity::new, MobCategory.MISC)
					.noLootTable()
					.sized(0.35f, 0.35f)
					.clientTrackingRange(8)
					.updateInterval(1));

	public static final Item CRYO_FOAM_CANNON = registerItem("cryo_foam_cannon", CryoFoamCannonItem::new,
			new Item.Properties().durability(650).repairable(Froststeel.SET.ingot).rarity(Rarity.RARE));

	public static final Item ANCHOR_CANNON = registerItem("anchor_cannon", AnchorCannonItem::new,
			new Item.Properties().durability(480).repairable(Items.IRON_INGOT).rarity(Rarity.RARE));

	public static final Item SMART_LOCK_SWARM_POD = registerItem("smart_lock_swarm_pod", SmartLockSwarmPodItem::new,
			new Item.Properties().durability(520).repairable(Industry.STEEL_INGOT).rarity(Rarity.EPIC));

	public static final Item TESLA_ARC_WELDER = registerItem("tesla_arc_welder", TeslaArcWelderItem::new,
			new Item.Properties().durability(720).repairable(Items.COPPER_INGOT).rarity(Rarity.RARE));

	public static final Item BASS_CANNON = registerItem("bass_cannon", BassCannonItem::new,
			new Item.Properties().durability(560).repairable(Items.GOLD_INGOT).rarity(Rarity.EPIC));

	private static final Set<UUID> SHATTERING = new HashSet<>();
	private static final DustParticleOptions SHATTER_CYAN = new DustParticleOptions(0x8EF2FF, 1.35f);

	private TechWeaponsA() {
	}

	private static <T extends Entity> EntityType<T> registerEntity(String name, EntityType.Builder<T> builder) {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, MyMod.id(name));
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
	}

	private static Item registerItem(String name, java.util.function.Function<Item.Properties, Item> factory,
			Item.Properties properties) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, MyMod.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(properties.setId(key)));
	}

	public static void initialize() {
		ServerLivingEntityEvents.AFTER_DAMAGE.register(TechWeaponsA::onAfterDamage);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			SmartLockSwarmPodItem.clear();
			SHATTERING.clear();
		});

		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.COMBAT).register(output -> {
			output.accept(CRYO_FOAM_CANNON);
			output.accept(ANCHOR_CANNON);
			output.accept(SMART_LOCK_SWARM_POD);
			output.accept(TESLA_ARC_WELDER);
			output.accept(BASS_CANNON);
		});
		CreativeModeTabEvents.modifyOutputEvent(ModCreativeTabs.FIREARMS_TAB_KEY).register(output -> {
			output.accept(CRYO_FOAM_CANNON);
			output.accept(ANCHOR_CANNON);
			output.accept(SMART_LOCK_SWARM_POD);
			output.accept(TESLA_ARC_WELDER);
			output.accept(BASS_CANNON);
		});
	}

	/**
	 * Cryo-Shatter combo: hitting a {@link #CRYO_FROZEN} mob with any non-cryo melee, heavy, or projectile attack
	 * shatters the ice for 2.5× total burst damage (+1.5× bonus burst on top of the triggering hit) plus an ice-shard AoE.
	 */
	private static void onAfterDamage(LivingEntity target, DamageSource source, float baseDamage, float damageTaken,
			boolean blocked) {
		if (blocked || damageTaken <= 0.5f || !(target.level() instanceof ServerLevel level)) {
			return;
		}
		if (!target.hasEffect(CRYO_FROZEN) || SHATTERING.contains(target.getUUID())) {
			return;
		}
		// Cryo-foam globs and passive freeze ticks build/refresh freeze rather than consuming shatter.
		if (source.getDirectEntity() instanceof CryoFoamEntity || source.is(DamageTypeTags.IS_FREEZING)) {
			return;
		}
		Entity attacker = source.getEntity();
		SHATTERING.add(target.getUUID());
		try {
			target.removeEffect(CRYO_FROZEN);
			target.setTicksFrozen(0);

			float bonusDamage = Math.max(5.0f, damageTaken * 1.5f);
			DamageSource shatterSource = attacker instanceof Player player
					? level.damageSources().playerAttack(player)
					: (attacker instanceof LivingEntity living ? level.damageSources().mobAttack(living) : level.damageSources().magic());

			if (target.isAlive()) {
				target.setInvulnerableTime(0);
				target.hurtServer(level, shatterSource, bonusDamage);
			}

			// Ice-shard AoE explosion around the shattered mob
			Vec3 center = target.position().add(0.0, target.getBbHeight() * 0.5, 0.0);
			double aoeRadius = 3.6;
			float aoeDamage = Math.max(3.5f, bonusDamage * 0.45f);
			for (LivingEntity nearby : level.getEntitiesOfClass(LivingEntity.class,
					new AABB(center, center).inflate(aoeRadius), e -> e != target && canDamage(attacker, e))) {
				if (nearby.position().distanceToSqr(center) > aoeRadius * aoeRadius) {
					continue;
				}
				nearby.hurtServer(level, shatterSource, aoeDamage);
				nearby.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 50, 1));
				Vec3 push = nearby.position().subtract(center);
				Vec3 horiz = new Vec3(push.x, 0.0, push.z);
				if (horiz.lengthSqr() > 1.0e-4) {
					horiz = horiz.normalize();
					nearby.push(horiz.x * 0.45, 0.22, horiz.z * 0.45);
					nearby.needsSync = true;
				}
			}

			// Dramatic ice shatter particles & audio
			level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BLUE_ICE.defaultBlockState()),
					center.x, center.y, center.z, 34, 0.55, 0.55, 0.55, 0.22);
			level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.PACKED_ICE.defaultBlockState()),
					center.x, center.y, center.z, 18, 0.45, 0.45, 0.45, 0.18);
			level.sendParticles(SHATTER_CYAN, center.x, center.y, center.z, 22, 0.7, 0.5, 0.7, 0.05);
			level.sendParticles(ParticleTypes.SNOWFLAKE, center.x, center.y, center.z, 20, 0.65, 0.5, 0.65, 0.1);
			level.playSound(null, center.x, center.y, center.z, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1.35f, 0.85f);
			level.playSound(null, center.x, center.y, center.z, SoundEvents.PLAYER_HURT_FREEZE, SoundSource.PLAYERS, 1.1f, 1.35f);
		} finally {
			SHATTERING.remove(target.getUUID());
		}
	}

	/** World-space position of the weapon muzzle in front of the player's main hand. */
	public static Vec3 muzzlePos(Player player) {
		Vec3 eye = player.getEyePosition();
		Vec3 look = player.getViewVector(1.0f);
		Vec3 right = new Vec3(-look.z, 0.0, look.x);
		right = right.lengthSqr() < 1.0e-6 ? new Vec3(1.0, 0.0, 0.0) : right.normalize();
		Vec3 up = right.cross(look);
		double side = player.getMainArm() == HumanoidArm.LEFT ? -1.0 : 1.0;
		return eye.add(look.scale(0.95)).add(right.scale(0.28 * side)).add(up.scale(-0.18));
	}

	/** True if {@code attacker} is allowed to hurt {@code target} (skips self, spectators, and attacker's own pets). */
	public static boolean canDamage(Entity attacker, LivingEntity target) {
		if (!target.isAlive() || target.isSpectator() || target == attacker) {
			return false;
		}
		if (target instanceof Player p && (p.isCreative() || p.isSpectator())) {
			return false;
		}
		if (attacker != null && target instanceof OwnableEntity ownable && attacker.equals(ownable.getOwner())) {
			return false;
		}
		return attacker == null || !target.isAlliedTo(attacker);
	}
}
