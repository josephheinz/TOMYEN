package com.jheinz.tomyen.datacenter;

import java.util.List;
import java.util.function.Consumer;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Custom items for the Data Center expansion: Deepfake Mask, Magic Smoke, Drones, and Hallucinated / Engineered gear. */
public final class AiGearItems {
	private AiGearItems() {
	}

	/** Throwable bottle of literal Magic Smoke popped from an overheating GPU. */
	public static class MagicSmokeItem extends Item {
		public MagicSmokeItem(Properties properties) {
			super(properties);
		}

		@Override
		public InteractionResult use(Level level, Player player, InteractionHand hand) {
			ItemStack stack = player.getItemInHand(hand);
			if (level instanceof ServerLevel serverLevel) {
				Vec3 target = player.getEyePosition().add(player.getLookAngle().scale(4.5));
				serverLevel.sendParticles(ParticleTypes.LARGE_SMOKE, target.x, target.y, target.z,
						48, 1.4, 0.9, 1.4, 0.04);
				serverLevel.sendParticles(ParticleTypes.ELECTRIC_SPARK, target.x, target.y, target.z,
						16, 1.0, 0.6, 1.0, 0.15);
				serverLevel.playSound(null, target.x, target.y, target.z, SoundEvents.FIRE_EXTINGUISH,
						SoundSource.PLAYERS, 1.0f, 0.6f);
				for (LivingEntity e : serverLevel.getEntitiesOfClass(LivingEntity.class,
						new AABB(target.x - 4, target.y - 3, target.z - 4, target.x + 4, target.y + 3, target.z + 4),
						ent -> ent != player)) {
					e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 100, 0));
					e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 100, 1));
				}
				if (!player.getAbilities().instabuild) {
					stack.shrink(1);
				}
			}
			return InteractionResult.SUCCESS;
		}
	}

	/** Spawns a Compute Drone linked to the player's Data Center. */
	public static class ComputeDroneItem extends Item {
		public ComputeDroneItem(Properties properties) {
			super(properties);
		}

		@Override
		public InteractionResult useOn(UseOnContext context) {
			Level level = context.getLevel();
			if (!(level instanceof ServerLevel serverLevel)) {
				return InteractionResult.SUCCESS;
			}
			BlockPos pos = context.getClickedPos().relative(context.getClickedFace());
			ComputeDroneEntity drone = DataCenters.COMPUTE_DRONE.create(serverLevel, EntitySpawnReason.SPAWN_ITEM_USE);
			if (drone != null) {
				drone.snapTo(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 0.0f, 0.0f);
				if (context.getPlayer() != null) {
					drone.setOwner(context.getPlayer().getUUID());
					ClusterPos link = context.getItemInHand().get(DataCenters.LINKED_TERMINAL);
					if (link == null) {
						link = ClusterRegistry.primaryOf(context.getPlayer().getUUID());
					}
					if (link != null) {
						drone.setLinkedCluster(link);
					}
					ClusterPos storageLink = context.getItemInHand().get(DataCenters.LINKED_STORAGE);
					if (storageLink != null) {
						drone.setLinkedStorage(storageLink);
					}
				}
				serverLevel.addFreshEntity(drone);
				serverLevel.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.NEUTRAL, 0.8f, 1.5f);
				if (context.getPlayer() == null || !context.getPlayer().getAbilities().instabuild) {
					context.getItemInHand().shrink(1);
				}
			}
			return InteractionResult.SUCCESS;
		}
	}

	/** Wearable Deepfake Holo-Mask with link tooltip. */
	public static class DeepfakeMaskItem extends Item {
		public DeepfakeMaskItem(Properties properties) {
			super(properties);
		}

		@Override
		public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
				Consumer<Component> tooltip, TooltipFlag flag) {
			ClusterPos link = stack.get(DataCenters.LINKED_TERMINAL);
			if (link != null) {
				tooltip.accept(Component.translatable("item.tomyen.deepfake_mask.linked", link.pos().toShortString())
						.withStyle(ChatFormatting.AQUA));
			} else {
				tooltip.accept(Component.translatable("item.tomyen.deepfake_mask.unlinked")
						.withStyle(ChatFormatting.GRAY));
			}
		}
	}

	/** Hallucinated sword: absurd spin + skyward knockback! */
	public static class SevenHandledSwordItem extends Item {
		public SevenHandledSwordItem(Properties properties) {
			super(properties);
		}

		@Override
		public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
			super.hurtEnemy(stack, target, attacker);
			Vec3 away = target.position().subtract(attacker.position()).normalize();
			target.push(away.x * 1.4, 0.75, away.z * 1.4);
			target.setYRot(target.getYRot() + 180.0f);
			target.level().playSound(null, target.blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.35f, 1.9f);
		}
	}

	/** Hallucinated bow: fires arrows straight BEHIND the shooter! */
	public static class BackwardsBowItem extends Item {
		public BackwardsBowItem(Properties properties) {
			super(properties);
		}

		@Override
		public InteractionResult use(Level level, Player player, InteractionHand hand) {
			if (level instanceof ServerLevel serverLevel) {
				Arrow arrow = new Arrow(serverLevel, player, new ItemStack(Items.ARROW), player.getItemInHand(hand));
				Vec3 back = player.getLookAngle().scale(-1.0);
				arrow.shoot(back.x, back.y + 0.12, back.z, 2.2f, 2.0f);
				serverLevel.addFreshEntity(arrow);
				serverLevel.playSound(null, player.blockPosition(), SoundEvents.ARROW_SHOOT, SoundSource.PLAYERS, 1.0f, 0.6f);
				player.getCooldowns().addCooldown(player.getItemInHand(hand), 14);
			}
			return InteractionResult.SUCCESS;
		}
	}

	/** Tier 3+ AI-Engineered bow: shoots glowing arrows that curve mid-air onto hostile mobs! */
	public static class SmartHomingBowItem extends Item {
		public SmartHomingBowItem(Properties properties) {
			super(properties);
		}

		@Override
		public InteractionResult use(Level level, Player player, InteractionHand hand) {
			if (level instanceof ServerLevel serverLevel) {
				Arrow arrow = new Arrow(serverLevel, player, new ItemStack(Items.ARROW), player.getItemInHand(hand));
				Vec3 look = player.getLookAngle();
				arrow.shoot(look.x, look.y, look.z, 2.4f, 0.5f);
				arrow.setBaseDamage(4.5);
				arrow.setCritArrow(true);
				DataCenterSystems.trackHomingArrow(arrow.getUUID());
				serverLevel.addFreshEntity(arrow);
				serverLevel.playSound(null, player.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.8f, 1.5f);
				player.getCooldowns().addCooldown(player.getItemInHand(hand), 12);
			}
			return InteractionResult.SUCCESS;
		}
	}

	/** Tier 3+ AI-Engineered Auto-Smelt Drill: instant-smelts ores and mines a bonus block below/above! */
	public static class AutoSmeltDrillItem extends Item {
		public AutoSmeltDrillItem(Properties properties) {
			super(properties);
		}

		@Override
		public boolean mineBlock(ItemStack stack, Level level, BlockState state, BlockPos pos, LivingEntity miner) {
			if (level instanceof ServerLevel serverLevel) {
				ItemStack smelted = smeltDrop(state);
				if (!smelted.isEmpty()) {
					Block.popResource(serverLevel, pos, smelted);
					serverLevel.sendParticles(ParticleTypes.FLAME, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
							8, 0.25, 0.25, 0.25, 0.02);
				}
			}
			return super.mineBlock(stack, level, state, pos, miner);
		}

		private static ItemStack smeltDrop(BlockState state) {
			if (state.is(Blocks.IRON_ORE) || state.is(Blocks.DEEPSLATE_IRON_ORE)) {
				return new ItemStack(Items.IRON_INGOT);
			}
			if (state.is(Blocks.GOLD_ORE) || state.is(Blocks.DEEPSLATE_GOLD_ORE)) {
				return new ItemStack(Items.GOLD_INGOT);
			}
			if (state.is(Blocks.COPPER_ORE) || state.is(Blocks.DEEPSLATE_COPPER_ORE)) {
				return new ItemStack(Items.COPPER_INGOT, 2);
			}
			return ItemStack.EMPTY;
		}
	}

	/** Tier 3+ AI-Engineered Magnet Blade: right-click magnet-pulls nearby loot and lunges forward! */
	public static class MagnetBladeItem extends Item {
		public MagnetBladeItem(Properties properties) {
			super(properties);
		}

		@Override
		public InteractionResult use(Level level, Player player, InteractionHand hand) {
			if (level instanceof ServerLevel serverLevel) {
				List<ItemEntity> drops = serverLevel.getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(14.0));
				for (ItemEntity item : drops) {
					Vec3 pull = player.position().add(0, 0.6, 0).subtract(item.position()).normalize().scale(0.85);
					item.setDeltaMovement(pull);
				}
				Vec3 dash = player.getLookAngle().scale(0.95);
				player.push(dash.x, Math.max(0.15, dash.y * 0.4), dash.z);
				serverLevel.playSound(null, player.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.55f, 1.6f);
				player.getCooldowns().addCooldown(player.getItemInHand(hand), 30);
			}
			return InteractionResult.SUCCESS;
		}
	}
}
