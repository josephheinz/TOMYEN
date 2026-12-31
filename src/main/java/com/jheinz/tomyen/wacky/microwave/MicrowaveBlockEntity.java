package com.jheinz.tomyen.wacky.microwave;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.item.crafting.SmokingRecipe;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;

import com.jheinz.tomyen.GunItem;
import com.jheinz.tomyen.ModItems;
import com.jheinz.tomyen.MyMod;
import com.jheinz.tomyen.wacky.WackyMachines;

/**
 * Runs the 80-tick (4-second) chaotic microwave cycle for {@link MicrowaveBlock} and syncs the active item to clients
 * so it spins on the glowing turntable inside the window!
 */
public class MicrowaveBlockEntity extends BlockEntity {
	public static final int CYCLE_TICKS = 80;
	private static final int METAL_SPARK_TICK = 35;
	private static final int METAL_EXPLODE_TICK = 60;
	private static final int EGG_POP_TICK = 50;
	private static final int EXPLOSIVE_POP_TICK = 50;

	private enum Outcome {
		WATER_BUCKET,
		EXPLOSIVE,
		METAL,
		EGG,
		FISH,
		COOKABLE_FOOD,
		ICE_OR_SNOW,
		MISC
	}

	private static final Set<String> TOMYEN_FISH_PATHS = Set.of(
			"abyssal_squidling", "anglerfish", "barracuda", "bluegill", "bog_eel", "brook_trout",
			"cave_blindfish", "cometfish", "crappie", "ember_puffer", "fish_fish", "flounder",
			"ghoulfish", "glowfin_tetra", "glowing_mutant_carp", "ice_char", "largemouth_bass",
			"mackerel", "magma_eel", "mahi_mahi", "moonscale_koi", "mooshroom_minnow", "mud_catfish",
			"parrotfish", "pike", "pixie_minnow", "red_snapper", "sculk_gulper", "starlit_gar",
			"sturgeon", "swordfish", "tuna", "walleye", "yellow_perch",
			"giant_catfish", "catfish_fillet", "cooked_catfish_fillet", "raw_shrimp", "cooked_shrimp",
			"sturgeon_steak", "swordfish_steak", "tuna_steak", "fish_fish_fish");

	private static final Set<Item> VANILLA_FISH = Set.of(
			Items.COD, Items.COOKED_COD, Items.SALMON, Items.COOKED_SALMON,
			Items.TROPICAL_FISH, Items.PUFFERFISH);

	private static final Set<Item> VANILLA_METAL_ITEMS = Set.of(
			Items.BUCKET, Items.LAVA_BUCKET, Items.MILK_BUCKET, Items.AXOLOTL_BUCKET,
			Items.COD_BUCKET, Items.SALMON_BUCKET, Items.TROPICAL_FISH_BUCKET, Items.PUFFERFISH_BUCKET,
			Items.TADPOLE_BUCKET, Items.SHEARS, Items.FLINT_AND_STEEL, Items.COMPASS, Items.RECOVERY_COMPASS,
			Items.CLOCK, Items.ANVIL, Items.CHIPPED_ANVIL, Items.DAMAGED_ANVIL, Items.HOPPER, Items.CAULDRON,
			Items.RAIL, Items.POWERED_RAIL, Items.DETECTOR_RAIL, Items.ACTIVATOR_RAIL,
			Items.BELL, Items.SHIELD, Items.TRIDENT, Items.MACE, Items.HEAVY_CORE,
			Items.SPYGLASS, Items.MINECART, Items.CHEST_MINECART, Items.FURNACE_MINECART,
			Items.HOPPER_MINECART, Items.TNT_MINECART, Items.IRON_BARS, Items.IRON_DOOR, Items.IRON_TRAPDOOR,
			Items.IRON_HORSE_ARMOR, Items.GOLDEN_HORSE_ARMOR);

	private static final List<String> METAL_KEYWORDS = List.of(
			"iron", "gold", "golden", "copper", "steel", "silver", "tungsten", "netherite",
			"chain", "metal", "alloy", "brass", "aluminium", "aluminum", "uranium",
			"voidsteel", "magmasteel", "froststeel", "star_steel", "bloom_steel",
			"ingot", "nugget", "scrap", "screws", "spring", "coil", "chip", "blade",
			"receiver", "barrel", "casing", "bullet", "shell", "railgun", "pistol", "rifle",
			"shotgun", "minigun", "drill", "wrench", "crowbar", "anvil", "hopper", "lightning_rod");

	private static final List<String> MISC_QUIPS = List.of(
			"DING! Warmed to an uneven lukewarm temperature.",
			"DING! Scorching hot on the outside, frozen in the middle.",
			"Zapped with mild 2.45 GHz radiation — seems totally fine!",
			"DING! Smells faintly of hot dust and nostalgia.",
			"DING! It is now mysteriously 3 degrees warmer.");

	private ItemStack cooking = ItemStack.EMPTY;
	private int ticksElapsed;

	public MicrowaveBlockEntity(BlockPos pos, BlockState state) {
		super(WackyMachines.MICROWAVE_ENTITY, pos, state);
	}

	public boolean isRunning() {
		return !cooking.isEmpty();
	}

	public ItemStack cookingItem() {
		return cooking;
	}

	public int ticksElapsed() {
		return ticksElapsed;
	}

	public int remainingTicks() {
		return Math.max(0, CYCLE_TICKS - ticksElapsed);
	}

	public void startCycle(ItemStack singleItem) {
		this.cooking = singleItem.copyWithCount(1);
		this.ticksElapsed = 0;
		setChanged();
	}

	private void finishCycle(ServerLevel level, BlockPos pos, BlockState state) {
		cooking = ItemStack.EMPTY;
		ticksElapsed = 0;
		if (state.getBlock() instanceof MicrowaveBlock && state.getValue(MicrowaveBlock.RUNNING)) {
			level.setBlock(pos, state.setValue(MicrowaveBlock.RUNNING, false), Block.UPDATE_ALL);
		}
		setChanged();
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, MicrowaveBlockEntity mw) {
		if (!(level instanceof ServerLevel serverLevel) || mw.cooking.isEmpty()) {
			return;
		}
		mw.ticksElapsed++;
		int t = mw.ticksElapsed;
		Outcome outcome = classify(serverLevel, mw.cooking);

		double cx = pos.getX() + 0.5;
		double cy = pos.getY() + 0.45;
		double cz = pos.getZ() + 0.5;

		// Low steady microwave hum every 12 ticks
		if (t % 12 == 1) {
			serverLevel.playSound(null, pos, SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.BLOCKS, 0.28f, 0.52f);
		}

		switch (outcome) {
			case METAL -> {
				if (t == METAL_SPARK_TICK) {
					serverLevel.playSound(null, pos, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.BLOCKS, 0.55f, 1.8f);
					serverLevel.playSound(null, pos, SoundEvents.COPPER_BULB_TURN_ON, SoundSource.BLOCKS, 0.9f, 1.6f);
					serverLevel.sendParticles(ParticleTypes.ELECTRIC_SPARK, cx, cy, cz, 24, 0.35, 0.25, 0.35, 0.12);
					notifyNearby(serverLevel, pos, Component.literal("METAL IN THE MICROWAVE!! STAND BACK!!")
							.withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
				} else if (t > METAL_SPARK_TICK && t < METAL_EXPLODE_TICK && t % 4 == 0) {
					serverLevel.playSound(null, pos, SoundEvents.COPPER_BULB_TURN_OFF, SoundSource.BLOCKS, 0.7f, 1.9f);
					serverLevel.sendParticles(ParticleTypes.ELECTRIC_SPARK, cx, cy, cz, 14, 0.32, 0.25, 0.32, 0.14);
					serverLevel.sendParticles(ParticleTypes.SMOKE, cx, cy + 0.2, cz, 5, 0.2, 0.15, 0.2, 0.03);
				} else if (t >= METAL_EXPLODE_TICK) {
					mw.finishCycle(serverLevel, pos, state);
					// Blast damage + knockback WITHOUT destroying the player's base!
					serverLevel.explode(null, cx, cy, cz, 2.4f, false, Level.ExplosionInteraction.NONE);
					serverLevel.sendParticles(ParticleTypes.LARGE_SMOKE, cx, cy + 0.2, cz, 22, 0.45, 0.35, 0.45, 0.06);
					serverLevel.sendParticles(ParticleTypes.ELECTRIC_SPARK, cx, cy + 0.1, cz, 32, 0.5, 0.4, 0.5, 0.2);
					serverLevel.sendParticles(ParticleTypes.FLAME, cx, cy + 0.15, cz, 14, 0.35, 0.25, 0.35, 0.07);
					ItemStack scrap = new ItemStack(ModItems.TECH_SCRAP);
					scrap.set(DataComponents.CUSTOM_NAME, Component.literal("Scorched Scrap").withStyle(ChatFormatting.DARK_GRAY));
					scrap.set(DataComponents.LORE, new ItemLore(List.of(
							Component.literal("You really put metal in the microwave.").withStyle(ChatFormatting.GRAY))));
					ejectFront(serverLevel, pos, state, scrap);
					notifyNearby(serverLevel, pos, Component.literal("KABOOM! Never put metal in the microwave!")
							.withStyle(ChatFormatting.RED));
				}
			}
			case EXPLOSIVE -> {
				if (t == 25 || t == 38) {
					serverLevel.playSound(null, pos, SoundEvents.TNT_PRIMED, SoundSource.BLOCKS, 0.8f, 1.4f);
					serverLevel.sendParticles(ParticleTypes.FLAME, cx, cy + 0.1, cz, 10, 0.25, 0.2, 0.25, 0.05);
				} else if (t >= EXPLOSIVE_POP_TICK) {
					mw.finishCycle(serverLevel, pos, state);
					serverLevel.explode(null, cx, cy, cz, 1.8f, false, Level.ExplosionInteraction.NONE);
					serverLevel.sendParticles(ParticleTypes.FLAME, cx, cy + 0.15, cz, 20, 0.4, 0.3, 0.4, 0.09);
					serverLevel.sendParticles(ParticleTypes.LARGE_SMOKE, cx, cy + 0.2, cz, 16, 0.35, 0.3, 0.35, 0.05);
					notifyNearby(serverLevel, pos, Component.literal("BOOM! Definitely NOT microwave-safe!")
							.withStyle(ChatFormatting.GOLD));
				}
			}
			case EGG -> {
				if (t == 36) {
					serverLevel.playSound(null, pos, SoundEvents.TURTLE_EGG_CRACK, SoundSource.BLOCKS, 0.9f, 1.3f);
				} else if (t >= EGG_POP_TICK) {
					ItemStack eggCopy = mw.cooking.copy();
					mw.finishCycle(serverLevel, pos, state);
					serverLevel.playSound(null, pos, SoundEvents.TURTLE_EGG_BREAK, SoundSource.BLOCKS, 1.0f, 1.15f);
					serverLevel.playSound(null, pos, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 0.5f, 1.85f);
					serverLevel.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, eggCopy.getItem()),
							cx, cy + 0.1, cz, 26, 0.35, 0.25, 0.35, 0.12);
					serverLevel.sendParticles(ParticleTypes.POOF, cx, cy + 0.15, cz, 14, 0.3, 0.25, 0.3, 0.05);
					ejectFront(serverLevel, pos, state, new ItemStack(Items.FEATHER, 1 + serverLevel.getRandom().nextInt(2)));
					notifyNearby(serverLevel, pos, Component.literal("POP! Exploded egg all over the inside of the microwave!")
							.withStyle(ChatFormatting.YELLOW));
				}
			}
			case FISH -> {
				if (t >= 20 && t % 6 == 0) {
					serverLevel.sendParticles(ParticleTypes.WITCH, cx, cy + 0.3, cz, 4, 0.22, 0.18, 0.22, 0.02);
					serverLevel.sendParticles(ParticleTypes.SNEEZE, cx, cy + 0.35, cz, 3, 0.2, 0.15, 0.2, 0.02);
				}
				if (t >= CYCLE_TICKS) {
					mw.finishCycle(serverLevel, pos, state);
					serverLevel.playSound(null, pos, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 0.9f, 0.85f);
					serverLevel.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.45f, 0.9f);
					serverLevel.sendParticles(ParticleTypes.WITCH, cx, cy + 0.2, cz, 18, 0.35, 0.25, 0.35, 0.05);
					serverLevel.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, cx, cy + 0.35, cz, 8, 0.2, 0.15, 0.2, 0.02);
					ejectFront(serverLevel, pos, state, new ItemStack(WackyMachines.CURSED_FISH));
					notifyNearby(serverLevel, pos, Component.literal("DING! You microwaved fish... the whole room smells terrible!")
							.withStyle(ChatFormatting.LIGHT_PURPLE));
				}
			}
			case COOKABLE_FOOD -> {
				if (t % 10 == 0) {
					serverLevel.sendParticles(ParticleTypes.CLOUD, cx, cy + 0.3, cz, 2, 0.15, 0.1, 0.15, 0.01);
				}
				if (t >= CYCLE_TICKS) {
					ItemStack cooked = resolveCookedFood(serverLevel, mw.cooking).orElse(mw.cooking.copy());
					mw.finishCycle(serverLevel, pos, state);
					serverLevel.playSound(null, pos, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 1.0f, 1.65f);
					serverLevel.playSound(null, pos, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.4f, 1.5f);
					serverLevel.sendParticles(ParticleTypes.CLOUD, cx, cy + 0.25, cz, 10, 0.22, 0.15, 0.22, 0.03);
					ejectFront(serverLevel, pos, state, cooked);
					notifyNearby(serverLevel, pos, Component.literal("DING! Freshly microwaved ")
							.append(cooked.getHoverName()).append("!")
							.withStyle(ChatFormatting.GREEN));
				}
			}
			case WATER_BUCKET -> {
				if (t % 8 == 0) {
					serverLevel.sendParticles(ParticleTypes.CLOUD, cx, cy + 0.3, cz, 4, 0.2, 0.15, 0.2, 0.03);
					serverLevel.playSound(null, pos, SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, SoundSource.BLOCKS, 0.6f, 1.2f);
				}
				if (t >= CYCLE_TICKS) {
					ItemStack bucket = mw.cooking.copy();
					mw.finishCycle(serverLevel, pos, state);
					serverLevel.playSound(null, pos, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 0.9f, 1.5f);
					serverLevel.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.7f, 1.1f);
					serverLevel.sendParticles(ParticleTypes.CLOUD, cx, cy + 0.3, cz, 18, 0.3, 0.25, 0.3, 0.05);
					ejectFront(serverLevel, pos, state, bucket);
					notifyNearby(serverLevel, pos, Component.literal("DING! Superheated boiling water! Careful, handle's hot!")
							.withStyle(ChatFormatting.AQUA));
				}
			}
			case ICE_OR_SNOW -> {
				if (t % 10 == 0) {
					serverLevel.sendParticles(ParticleTypes.SPLASH, cx, cy + 0.15, cz, 5, 0.2, 0.1, 0.2, 0.02);
				}
				if (t >= CYCLE_TICKS) {
					ItemStack input = mw.cooking.copy();
					mw.finishCycle(serverLevel, pos, state);
					serverLevel.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.8f, 1.3f);
					serverLevel.playSound(null, pos, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 0.8f, 1.5f);
					serverLevel.sendParticles(ParticleTypes.SPLASH, cx, cy + 0.2, cz, 20, 0.3, 0.2, 0.3, 0.05);
					serverLevel.sendParticles(ParticleTypes.CLOUD, cx, cy + 0.3, cz, 10, 0.25, 0.2, 0.25, 0.03);
					if (input.is(Items.BLUE_ICE)) {
						ejectFront(serverLevel, pos, state, new ItemStack(Items.PACKED_ICE));
						notifyNearby(serverLevel, pos, Component.literal("DING! Thawed Blue Ice down to Packed Ice!").withStyle(ChatFormatting.AQUA));
					} else if (input.is(Items.PACKED_ICE)) {
						ejectFront(serverLevel, pos, state, new ItemStack(Items.ICE));
						notifyNearby(serverLevel, pos, Component.literal("DING! Thawed Packed Ice down to Ice!").withStyle(ChatFormatting.AQUA));
					} else if (input.is(Items.POWDER_SNOW_BUCKET)) {
						ejectFront(serverLevel, pos, state, new ItemStack(Items.WATER_BUCKET));
						notifyNearby(serverLevel, pos, Component.literal("DING! Melted Powder Snow into warm water!").withStyle(ChatFormatting.AQUA));
					} else {
						notifyNearby(serverLevel, pos, Component.literal("Pssshhh... It melted completely into lukewarm steam!").withStyle(ChatFormatting.AQUA));
					}
				}
			}
			case MISC -> {
				if (t == 45) {
					serverLevel.sendParticles(ParticleTypes.ELECTRIC_SPARK, cx, cy + 0.1, cz, 6, 0.2, 0.15, 0.2, 0.05);
				}
				if (t >= CYCLE_TICKS) {
					ItemStack returned = mw.cooking.copy();
					mw.finishCycle(serverLevel, pos, state);
					serverLevel.playSound(null, pos, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 0.9f, 1.55f);
					serverLevel.sendParticles(ParticleTypes.CLOUD, cx, cy + 0.25, cz, 8, 0.2, 0.15, 0.2, 0.02);
					serverLevel.sendParticles(ParticleTypes.ELECTRIC_SPARK, cx, cy + 0.15, cz, 8, 0.2, 0.15, 0.2, 0.06);
					ejectFront(serverLevel, pos, state, returned);
					String quip = MISC_QUIPS.get(serverLevel.getRandom().nextInt(MISC_QUIPS.size()));
					notifyNearby(serverLevel, pos, Component.literal(quip).withStyle(ChatFormatting.YELLOW));
				}
			}
		}
	}

	private static Outcome classify(ServerLevel level, ItemStack stack) {
		if (stack.is(Items.WATER_BUCKET)) {
			return Outcome.WATER_BUCKET;
		}
		if (isIceOrSnow(stack)) {
			return Outcome.ICE_OR_SNOW;
		}
		if (isExplosive(stack)) {
			return Outcome.EXPLOSIVE;
		}
		if (isEgg(stack)) {
			return Outcome.EGG;
		}
		if (isFish(stack)) {
			return Outcome.FISH;
		}
		if (isMetal(stack)) {
			return Outcome.METAL;
		}
		if (resolveCookedFood(level, stack).isPresent()) {
			return Outcome.COOKABLE_FOOD;
		}
		return Outcome.MISC;
	}

	private static boolean isIceOrSnow(ItemStack stack) {
		return stack.is(Items.ICE) || stack.is(Items.PACKED_ICE) || stack.is(Items.BLUE_ICE)
				|| stack.is(Items.SNOWBALL) || stack.is(Items.SNOW_BLOCK) || stack.is(Items.SNOW)
				|| stack.is(Items.POWDER_SNOW_BUCKET);
	}

	private static boolean isExplosive(ItemStack stack) {
		if (stack.is(Items.TNT) || stack.is(Items.GUNPOWDER) || stack.is(Items.FIRE_CHARGE)
				|| stack.is(Items.FIREWORK_ROCKET) || stack.is(Items.FIREWORK_STAR)) {
			return true;
		}
		String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
		return path.contains("grenade") || path.contains("molotov") || path.contains("pipe_bomb")
				|| path.contains("rocket") || path.contains("napalm") || path.contains("tnt");
	}

	private static boolean isEgg(ItemStack stack) {
		return stack.is(Items.EGG) || stack.is(Items.BROWN_EGG) || stack.is(Items.BLUE_EGG)
				|| stack.is(Items.TURTLE_EGG) || stack.is(Items.SNIFFER_EGG);
	}

	public static boolean isFish(ItemStack stack) {
		if (stack.is(WackyMachines.CURSED_FISH)) {
			return false;
		}
		if (stack.is(ItemTags.FISHES) || VANILLA_FISH.contains(stack.getItem())) {
			return true;
		}
		Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
		if (MyMod.MOD_ID.equals(id.getNamespace())) {
			String path = id.getPath();
			if (TOMYEN_FISH_PATHS.contains(path)) {
				return true;
			}
			if (path.startsWith("cooked_") && TOMYEN_FISH_PATHS.contains(path.substring("cooked_".length()))) {
				return true;
			}
		}
		return false;
	}

	public static boolean isMetal(ItemStack stack) {
		if (stack.getItem() instanceof GunItem || VANILLA_METAL_ITEMS.contains(stack.getItem())) {
			return true;
		}
		// Never treat edible golden food (golden apple / golden carrot) as exploding metal? Wait — golden apple IS funny or metal; keep food safe if it's purely organic, allow actual metal items!
		if (stack.has(DataComponents.FOOD) && !stack.is(Items.GOLDEN_APPLE) && !stack.is(Items.ENCHANTED_GOLDEN_APPLE)) {
			return false;
		}
		String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
		if (path.equals("golden_apple") || path.equals("enchanted_golden_apple") || path.equals("golden_carrot")) {
			return false;
		}
		for (String kw : METAL_KEYWORDS) {
			if (path.contains(kw)) {
				return true;
			}
		}
		return false;
	}

	private static Optional<ItemStack> resolveCookedFood(ServerLevel level, ItemStack stack) {
		SingleRecipeInput input = new SingleRecipeInput(stack);
		Optional<RecipeHolder<SmokingRecipe>> smoked = level.recipeAccess().getRecipeFor(RecipeType.SMOKING, input, level);
		if (smoked.isPresent()) {
			ItemStack out = smoked.get().value().assemble(input);
			if (!out.isEmpty() && out.has(DataComponents.FOOD)) {
				return Optional.of(out);
			}
		}
		Optional<RecipeHolder<SmeltingRecipe>> smelted = level.recipeAccess().getRecipeFor(RecipeType.SMELTING, input, level);
		if (smelted.isPresent()) {
			ItemStack out = smelted.get().value().assemble(input);
			if (!out.isEmpty() && out.has(DataComponents.FOOD)) {
				return Optional.of(out);
			}
		}
		return Optional.empty();
	}

	private static void ejectFront(ServerLevel level, BlockPos pos, BlockState state, ItemStack stack) {
		if (stack.isEmpty()) {
			return;
		}
		Direction dir = state.hasProperty(MicrowaveBlock.FACING) ? state.getValue(MicrowaveBlock.FACING) : Direction.NORTH;
		double x = pos.getX() + 0.5 + dir.getStepX() * 0.62;
		double y = pos.getY() + 0.35;
		double z = pos.getZ() + 0.5 + dir.getStepZ() * 0.62;
		ItemEntity drop = new ItemEntity(level, x, y, z, stack);
		drop.setDeltaMovement(dir.getStepX() * 0.14, 0.16, dir.getStepZ() * 0.14);
		level.addFreshEntity(drop);
	}

	private static void notifyNearby(ServerLevel level, BlockPos pos, Component message) {
		for (ServerPlayer player : level.getEntitiesOfClass(ServerPlayer.class, new AABB(pos).inflate(10.0))) {
			player.sendOverlayMessage(message);
		}
	}

	@Override
	public void setChanged() {
		super.setChanged();
		if (level != null && !level.isClientSide()) {
			level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
		}
	}

	@Override
	public ClientboundBlockEntityDataPacket getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		return saveWithoutMetadata(registries);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		cooking = input.read("cooking", ItemStack.CODEC).orElse(ItemStack.EMPTY);
		ticksElapsed = input.getIntOr("ticks_elapsed", 0);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		if (!cooking.isEmpty()) {
			output.store("cooking", ItemStack.CODEC, cooking);
			output.putInt("ticks_elapsed", ticksElapsed);
		}
	}

	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		if (level != null && !cooking.isEmpty()) {
			Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, cooking);
			cooking = ItemStack.EMPTY;
		}
	}
}
