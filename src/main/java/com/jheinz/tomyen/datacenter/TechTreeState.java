package com.jheinz.tomyen.datacenter;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import com.jheinz.tomyen.MyMod;

/**
 * World-persisted Computing Tech Tree progress. All online Data Center clusters feed their Compute Points (multiplied
 * by AI Research Acceleration!) into the active research node, unlocking advanced GPUs, AI Training, and machines.
 */
public final class TechTreeState extends SavedData {
	public static final Codec<TechTreeState> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.INT.optionalFieldOf("unlocked_mask", 0).forGetter(s -> s.unlockedMask),
			Codec.INT.optionalFieldOf("active_index", 0).forGetter(s -> s.activeNodeIndex),
			Codec.INT.optionalFieldOf("progress", 0).forGetter(s -> s.progress),
			Codec.INT.optionalFieldOf("highest_ai_tier", 0).forGetter(s -> s.highestAiTier))
			.apply(i, TechTreeState::new));

	public static final SavedDataType<TechTreeState> TYPE = new SavedDataType<>(
			MyMod.id("datacenter_tech_tree"), TechTreeState::new, CODEC, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

	private int unlockedMask;
	private int activeNodeIndex = 0; // Default to first starter research (16 MB Voodoo 3D) so compute starts flowing immediately!
	private int progress;
	private int highestAiTier;

	public TechTreeState() {
	}

	private TechTreeState(int unlockedMask, int activeNodeIndex, int progress, int highestAiTier) {
		this.unlockedMask = unlockedMask;
		this.activeNodeIndex = activeNodeIndex;
		this.progress = progress;
		this.highestAiTier = highestAiTier;
	}

	public static TechTreeState get(ServerLevel level) {
		ServerLevel overworld = level.getServer().overworld();
		return overworld.getDataStorage().computeIfAbsent(TYPE);
	}

	public int unlockedMask() {
		return unlockedMask;
	}

	public int activeNodeIndex() {
		return activeNodeIndex;
	}

	public int progress() {
		return progress;
	}

	public int highestAiTier() {
		return highestAiTier;
	}

	public boolean isUnlocked(String nodeId) {
		return TechTree.isUnlocked(unlockedMask, nodeId);
	}

	public boolean isAiTrainingUnlocked() {
		return isUnlocked(TechTree.AI_TRAINING_NODE);
	}

	public boolean isAiAlchemyUnlocked() {
		return isUnlocked(TechTree.AI_ALCHEMY_NODE);
	}

	public void recordAiTier(MinecraftServer server, int tier) {
		if (tier > highestAiTier) {
			highestAiTier = tier;
			setDirty();
			syncAll(server);
		}
	}

	public boolean selectResearch(MinecraftServer server, int index) {
		if (index < 0) {
			activeNodeIndex = -1;
			progress = 0;
			setDirty();
			syncAll(server);
			return true;
		}
		TechTree.Node node = TechTree.byIndex(index);
		if (node == null || !TechTree.canResearch(unlockedMask, node, highestAiTier)) {
			return false;
		}
		if (activeNodeIndex != index) {
			activeNodeIndex = index;
			progress = 0;
			setDirty();
			syncAll(server);
		}
		return true;
	}

	public void unlockAllCreative(MinecraftServer server) {
		unlockedMask = TechTree.allUnlockedMask();
		highestAiTier = Math.max(highestAiTier, ClusterStats.MAX_MODEL_TIER);
		activeNodeIndex = -1;
		progress = 0;
		setDirty();
		syncAll(server);
		syncAllRecipes(server);
	}

	/** Feeds 1 second of cluster compute into the active research node, accelerated by trained AI models! */
	public void feedCompute(ServerLevel level, int rawFlops, int clusterAiTier) {
		if (rawFlops <= 0) {
			return;
		}
		if (clusterAiTier > highestAiTier) {
			highestAiTier = clusterAiTier;
		}
		int effectiveTier = Math.max(highestAiTier, clusterAiTier);
		TechTree.Node active = TechTree.byIndex(activeNodeIndex);
		if (active == null || !TechTree.canResearch(unlockedMask, active, effectiveTier)) {
			activeNodeIndex = findNextAvailable(effectiveTier);
			progress = 0;
			active = TechTree.byIndex(activeNodeIndex);
			if (active == null) {
				return;
			}
		}

		double mult = TechTree.aiResearchMultiplier(effectiveTier);
		int gain = Math.max(1, (int) Math.round(rawFlops * mult));
		progress += gain;
		setDirty();

		if (progress >= active.cost()) {
			unlockedMask |= active.bit();
			progress = 0;
			String completedTitle = active.title();
			boolean unlockedAi = TechTree.AI_TRAINING_NODE.equals(active.id());
			boolean unlockedAlchemy = TechTree.AI_ALCHEMY_NODE.equals(active.id());
			activeNodeIndex = findNextAvailable(effectiveTier);

			MinecraftServer server = level.getServer();
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				player.level().playSound(null, player.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.8f, 1.15f);
				player.sendSystemMessage(Component.literal("[Tech Tree] Researched: " + completedTitle + "!")
						.withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD));
				if (unlockedAi) {
					player.sendSystemMessage(Component.literal(
							"[AI Unlocked] You can now Train AI in your Cluster Terminal to accelerate research (2x-20x) and optimize legacy GPUs!")
							.withStyle(ChatFormatting.AQUA));
				} else if (unlockedAlchemy) {
					player.sendSystemMessage(Component.literal(
							"[AI Alchemy Unlocked] Craft an Alchemical Weights Drive and AI Transmutation Table to synthesize ANY item using cluster FLOPS!")
							.withStyle(ChatFormatting.GOLD));
				}
			}
			syncAllRecipes(server);
		}
		syncAll(level.getServer());
	}

	private int findNextAvailable(int aiTier) {
		for (TechTree.Node n : TechTree.NODES) {
			if (TechTree.canResearch(unlockedMask, n, aiTier)) {
				return n.index();
			}
		}
		return -1;
	}

	public DataCenterNetworking.TechTreeSync toPayload() {
		return new DataCenterNetworking.TechTreeSync(unlockedMask, activeNodeIndex, progress, highestAiTier);
	}

	public void syncTo(ServerPlayer player) {
		DataCenterNetworking.sendSync(player, toPayload());
		syncRecipes(player);
	}

	/**
	 * Keeps each player's Crafting Table Recipe Book strictly aligned with researched Tech Tree nodes:
	 * unresearched AI/GPU recipes stay hidden, and newly researched nodes pop right into the Recipe Book.
	 */
	public void syncRecipes(ServerPlayer player) {
		MinecraftServer server = player.level().getServer();
		if (server == null) {
			return;
		}
		RecipeManager recipes = server.getRecipeManager();
		List<RecipeHolder<?>> toUnlock = new ArrayList<>();
		List<RecipeHolder<?>> toLock = new ArrayList<>();
		for (TechTree.Node node : TechTree.NODES) {
			boolean unlocked = (unlockedMask & node.bit()) != 0;
			for (Supplier<Item> sup : node.unlocks()) {
				Identifier id = BuiltInRegistries.ITEM.getKey(sup.get());
				ResourceKey<Recipe<?>> key = ResourceKey.create(Registries.RECIPE, id);
				recipes.byKey(key).ifPresent(holder -> {
					if (unlocked) {
						toUnlock.add(holder);
					} else {
						toLock.add(holder);
					}
				});
			}
		}
		if (!toLock.isEmpty()) {
			player.resetRecipes(toLock);
		}
		if (!toUnlock.isEmpty()) {
			player.awardRecipes(toUnlock);
		}
	}

	public void syncAllRecipes(MinecraftServer server) {
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			syncRecipes(p);
		}
	}

	public void syncAll(MinecraftServer server) {
		DataCenterNetworking.TechTreeSync payload = toPayload();
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			DataCenterNetworking.sendSync(p, payload);
		}
	}
}
