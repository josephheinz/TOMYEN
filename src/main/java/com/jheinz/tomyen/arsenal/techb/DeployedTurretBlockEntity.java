package com.jheinz.tomyen.arsenal.techb;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Autonomous twin-barrel mini-turret brain: tracks &amp; shoots hostile mobs within 14 blocks for 30 seconds
 * (600 ticks) or 40 shots, then self-destructs in a crisp tactical non-griefing mini-explosion!
 */
public class DeployedTurretBlockEntity extends BlockEntity {
	public static final int MAX_LIFETIME_TICKS = 600; // 30 seconds
	public static final int MAX_SHOTS = 40;
	private static final double RANGE = 14.0;
	private static final int FIRE_INTERVAL = 10;
	private static final DustParticleOptions RED_TRACER = new DustParticleOptions(0xFF4238, 0.9f);

	private int ticksLeft = MAX_LIFETIME_TICKS;
	private int shotsLeft = MAX_SHOTS;
	private int fireCooldown = 12;
	private @Nullable UUID ownerUuid;

	public DeployedTurretBlockEntity(BlockPos pos, BlockState state) {
		super(TechWeaponsB.DEPLOYED_TURRET_ENTITY, pos, state);
	}

	public void setOwnerUuid(UUID uuid) {
		this.ownerUuid = uuid;
		setChanged();
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, DeployedTurretBlockEntity turret) {
		if (!(level instanceof ServerLevel serverLevel)) {
			return;
		}
		turret.ticksLeft--;
		// Countdown beeps during final 1.5 seconds before self-destruct
		if (turret.ticksLeft == 30 || turret.ticksLeft == 20 || turret.ticksLeft == 10) {
			serverLevel.playSound(null, pos, SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.BLOCKS, 0.7f, 1.85f);
			serverLevel.sendParticles(RED_TRACER, pos.getX() + 0.5, pos.getY() + 0.85, pos.getZ() + 0.5,
					6, 0.25, 0.2, 0.25, 0.02);
		}
		if (turret.ticksLeft <= 0 || turret.shotsLeft <= 0) {
			turret.selfDestruct(serverLevel, pos);
			return;
		}
		if (turret.fireCooldown > 0) {
			turret.fireCooldown--;
			return;
		}

		Vec3 origin = new Vec3(pos.getX() + 0.5, pos.getY() + 0.75, pos.getZ() + 0.5);
		List<LivingEntity> hostiles = serverLevel.getEntitiesOfClass(LivingEntity.class,
				new AABB(pos).inflate(RANGE),
				e -> e instanceof Enemy && e.isAlive() && !e.isInvisible()
						&& e.distanceToSqr(origin) <= RANGE * RANGE
						&& hasLineOfSight(serverLevel, origin, e));

		if (hostiles.isEmpty()) {
			if (state.getValue(DeployedTurretBlock.FIRING)) {
				level.setBlock(pos, state.setValue(DeployedTurretBlock.FIRING, false), Block.UPDATE_ALL);
			}
			turret.fireCooldown = 6;
			return;
		}

		hostiles.sort(Comparator.comparingDouble(e -> e.distanceToSqr(origin)));
		LivingEntity target = hostiles.getFirst();
		Vec3 aim = target.getBoundingBox().getCenter();
		Vec3 delta = aim.subtract(origin);

		// Snap turret facing toward target
		Direction desired = Direction.getApproximateNearest(delta.x, 0.0, delta.z);
		if (!desired.getAxis().isHorizontal()) {
			desired = state.getValue(DeployedTurretBlock.FACING);
		}
		if (state.getValue(DeployedTurretBlock.FACING) != desired || !state.getValue(DeployedTurretBlock.FIRING)) {
			level.setBlock(pos, state.setValue(DeployedTurretBlock.FACING, desired).setValue(DeployedTurretBlock.FIRING, true),
					Block.UPDATE_ALL);
		}

		// Draw crisp twin-barrel tracer particles
		int steps = Math.max(6, (int) (delta.length() * 2.2));
		for (int i = 1; i <= steps; i++) {
			double t = (double) i / steps;
			serverLevel.sendParticles(i % 2 == 0 ? RED_TRACER : ParticleTypes.ELECTRIC_SPARK,
					origin.x + delta.x * t, origin.y + delta.y * t, origin.z + delta.z * t,
					1, 0.02, 0.02, 0.02, 0.0);
		}

		Player owner = turret.ownerUuid != null ? serverLevel.getPlayerByUUID(turret.ownerUuid) : null;
		var dmgSrc = owner != null
				? serverLevel.damageSources().playerAttack(owner)
				: serverLevel.damageSources().magic();
		target.hurtServer(serverLevel, dmgSrc, 4.5f);
		serverLevel.playSound(null, pos, SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.BLOCKS, 0.6f, 1.85f);
		serverLevel.sendParticles(ParticleTypes.SMOKE, origin.x, origin.y + 0.05, origin.z, 3, 0.12, 0.08, 0.12, 0.02);

		turret.shotsLeft--;
		turret.fireCooldown = FIRE_INTERVAL;
		turret.setChanged();
	}

	private static boolean hasLineOfSight(ServerLevel level, Vec3 from, LivingEntity target) {
		Vec3 to = target.getEyePosition();
		var hit = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, target));
		return hit.getType() == HitResult.Type.MISS;
	}

	private void selfDestruct(ServerLevel level, BlockPos pos) {
		double cx = pos.getX() + 0.5;
		double cy = pos.getY() + 0.5;
		double cz = pos.getZ() + 0.5;
		level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
		// Non-griefing tactical mini-explosion + 8 blast damage to nearby hostiles
		level.explode(null, cx, cy, cz, 1.6f, false, Level.ExplosionInteraction.NONE);
		Player owner = ownerUuid != null ? level.getPlayerByUUID(ownerUuid) : null;
		for (LivingEntity foe : level.getEntitiesOfClass(LivingEntity.class, new AABB(pos).inflate(3.5),
				e -> e instanceof Enemy && e.isAlive())) {
			foe.hurtServer(level, owner != null ? level.damageSources().playerAttack(owner) : level.damageSources().explosion(null), 8.0f);
		}
		level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, cx, cy, cz, 1, 0.0, 0.0, 0.0, 0.0);
		level.sendParticles(ParticleTypes.FLAME, cx, cy, cz, 18, 0.5, 0.5, 0.5, 0.12);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		ticksLeft = input.getIntOr("ticks_left", MAX_LIFETIME_TICKS);
		shotsLeft = input.getIntOr("shots_left", MAX_SHOTS);
		fireCooldown = input.getIntOr("cooldown", 10);
		ownerUuid = input.read("owner", UUIDUtil.CODEC).orElse(null);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putInt("ticks_left", ticksLeft);
		output.putInt("shots_left", shotsLeft);
		output.putInt("cooldown", fireCooldown);
		output.storeNullable("owner", UUIDUtil.CODEC, ownerUuid);
	}
}
