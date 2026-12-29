package com.jheinz.tomyen.client.datacenter;

import com.jheinz.tomyen.datacenter.DataCenterNetworking;
import com.jheinz.tomyen.datacenter.TechTree;

/** Client-side cache of the world's Computing Tech Tree state for the Cluster Terminal UI and item tooltips. */
public final class TechTreeClientCache {
	private static int unlockedMask;
	private static int activeNodeIndex = 0;
	private static int progress;
	private static int highestAiTier;

	private TechTreeClientCache() {
	}

	public static void apply(DataCenterNetworking.TechTreeSync payload) {
		unlockedMask = payload.unlockedMask();
		activeNodeIndex = payload.activeNodeIndex();
		progress = payload.progress();
		highestAiTier = payload.highestAiTier();
	}

	public static int unlockedMask() {
		return unlockedMask;
	}

	public static int activeNodeIndex() {
		return activeNodeIndex;
	}

	public static int progress() {
		return progress;
	}

	public static int highestAiTier() {
		return highestAiTier;
	}

	public static boolean isUnlocked(String nodeId) {
		return TechTree.isUnlocked(unlockedMask, nodeId);
	}

	public static boolean isAiTrainingUnlocked() {
		return isUnlocked(TechTree.AI_TRAINING_NODE);
	}
}
