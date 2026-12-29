package com.jheinz.tomyen.datacenter;

/**
 * Live telemetry snapshot for a Data Center cluster.
 *
 * <p>Temperatures are in °C: below {@link #OVERHEAT_TEMP} is nominal, {@link #OVERHEAT_TEMP}..{@link #MELTDOWN_TEMP}
 * triggers thermal hallucinations across every connected AI device, and {@link #MELTDOWN_TEMP}+ risks Magic Smoke
 * blowouts.
 */
public record ClusterStats(
		int flops,
		int heat,
		int cooling,
		int modelTier,
		int trainingPercent,
		boolean powered,
		boolean overclocked,
		boolean hasSafetyChip,
		int rackCount,
		int gpuCount,
		boolean rogueAlert
) {
	public static final int OVERHEAT_TEMP = 80;
	public static final int MELTDOWN_TEMP = 100;
	public static final int MAX_MODEL_TIER = 5;

	public static final ClusterStats OFFLINE = new ClusterStats(0, 22, 0, 0, 0, false, false, true, 0, 0, false);

	public boolean isOnline() {
		return powered && flops > 0;
	}

	public boolean isOverheating() {
		return isOnline() && heat >= OVERHEAT_TEMP;
	}

	public boolean isMeltdown() {
		return isOnline() && heat >= MELTDOWN_TEMP;
	}

	/** Every AI app checks this to decide when to act unhinged. */
	public boolean isHallucinating() {
		return isOverheating();
	}

	public String modelName() {
		return switch (modelTier) {
			case 0 -> "No AI (Pre-AI)";
			case 1 -> "Nano-Slop 1B";
			case 2 -> "Mid-LLM 13B";
			case 3 -> "Reasoner 70B";
			case 4 -> "Hyperscale 405B";
			case 5 -> "Frontier AGI";
			default -> "No AI (Pre-AI)";
		};
	}

	/** Minimum FLOPS required to train up to the next tier. */
	public static int flopsForNextTier(int currentTier) {
		return switch (currentTier) {
			case 0 -> 60;
			case 1 -> 140;
			case 2 -> 320;
			case 3 -> 700;
			case 4 -> 1500;
			default -> Integer.MAX_VALUE;
		};
	}
}
