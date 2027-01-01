package com.jheinz.tomyen.client.neuralink;

import java.util.Locale;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.phys.AABB;

import com.jheinz.tomyen.datacenter.ComputeDroneEntity;
import com.jheinz.tomyen.datacenter.DataCenters;
import com.jheinz.tomyen.datacenter.GearReforge;
import com.jheinz.tomyen.datacenter.RogueMainframeEntity;
import com.jheinz.tomyen.datacenter.RolledStats;
import com.jheinz.tomyen.holy.HolyLight;
import com.jheinz.tomyen.neuralink.NeuralTargets;
import com.jheinz.tomyen.neuralink.NeuralinkItem;
import com.jheinz.tomyen.neuralink.NeuralinkModule;
import com.jheinz.tomyen.silver.EvilBane;

import static com.jheinz.tomyen.client.neuralink.NeuralStyle.DIM;
import static com.jheinz.tomyen.client.neuralink.NeuralStyle.TEXT;
import static com.jheinz.tomyen.client.neuralink.NeuralStyle.argb;

/**
 * Tactical Appraisal ({@link NeuralinkModule#MARKET_SCANNER}):
 * <ul>
 *   <li>Crosshair cybernetic bracket readout when aiming at any {@link LivingEntity} within 24m:
 *       {@code [Name | HP/MaxHP | ARM | Weakness Tag]}.</li>
 *   <li>Subtle rising colored particle beacons on nearby rare, epic, reforged, rolled, or encrypted-drive
 *       {@link ItemEntity} drops within 20m.</li>
 * </ul>
 */
public final class MarketScannerClient {
	private static final double SCAN_RANGE = 24.0;
	private static final double BEACON_RANGE = 20.0;
	private static final int ACCENT = NeuralinkModule.MARKET_SCANNER.color();

	private record Tag(String label, int color) {
	}

	private MarketScannerClient() {
	}

	/** Draws the sleek cybernetic bracket readout below the crosshair when aiming at a LivingEntity within 24m. */
	public static void extractHud(GuiGraphicsExtractor graphics, Minecraft minecraft, LocalPlayer player) {
		Entity looked = NeuralTargets.lookedAt(player, SCAN_RANGE, e -> e instanceof LivingEntity && e != player);
		if (!(looked instanceof LivingEntity target)) {
			return;
		}
		Font font = minecraft.font;
		String name = target.getDisplayName().getString();
		String hp = String.format(Locale.ROOT, "%.0f/%.0f HP", Math.ceil(target.getHealth()), Math.ceil(target.getMaxHealth()));
		int armor = target.getArmorValue();
		String arm = "ARM " + armor;
		Tag tag = classify(target);

		String sep = " | ";
		int totalW = font.width(name) + font.width(sep) + font.width(hp) + font.width(sep) + font.width(arm)
				+ font.width(sep) + font.width(tag.label());
		int padX = 7;
		int panelW = totalW + padX * 2;
		int panelH = 15;
		int cx = graphics.guiWidth() / 2;
		int y0 = graphics.guiHeight() / 2 + 18;
		int x0 = cx - panelW / 2;
		int x1 = x0 + panelW;
		int y1 = y0 + panelH;

		NeuralStyle.panel(graphics, x0, y0, x1, y1, ACCENT);
		int x = x0 + padX;
		int ty = y0 + 4;
		graphics.text(font, name, x, ty, TEXT, false);
		x += font.width(name);
		graphics.text(font, sep, x, ty, DIM, false);
		x += font.width(sep);
		float hpFrac = target.getHealth() / Math.max(1.0f, target.getMaxHealth());
		int hpColor = hpFrac > 0.5f ? 0x6BFF8E : hpFrac > 0.25f ? 0xFFBD2E : 0xFF4D6A;
		graphics.text(font, hp, x, ty, argb(0xFF, hpColor), false);
		x += font.width(hp);
		graphics.text(font, sep, x, ty, DIM, false);
		x += font.width(sep);
		graphics.text(font, arm, x, ty, argb(0xFF, 0x9CD8FF), false);
		x += font.width(arm);
		graphics.text(font, sep, x, ty, DIM, false);
		x += font.width(sep);
		graphics.text(font, tag.label(), x, ty, argb(0xFF, tag.color()), false);
	}

	/** Spawns subtle rising colored ground beacons on valuable dropped items within 20m. */
	public static void tickBeacons(Minecraft minecraft) {
		LocalPlayer player = minecraft.player;
		ClientLevel level = minecraft.level;
		if (player == null || level == null || player.tickCount % 4 != 0) {
			return;
		}
		if (!NeuralinkItem.isActive(player, NeuralinkModule.MARKET_SCANNER)) {
			return;
		}
		AABB area = player.getBoundingBox().inflate(BEACON_RANGE);
		for (ItemEntity itemEntity : level.getEntitiesOfClass(ItemEntity.class, area, Entity::isAlive)) {
			int color = beaconColor(itemEntity.getItem());
			if (color < 0) {
				continue;
			}
			DustParticleOptions dust = new DustParticleOptions(color, 0.85f);
			double x = itemEntity.getX();
			double y = itemEntity.getY() + 0.25;
			double z = itemEntity.getZ();
			for (int h = 0; h < 3; h++) {
				level.addParticle(dust, x, y + h * 0.45, z, 0.0, 0.03, 0.0);
			}
		}
	}

	private static int beaconColor(ItemStack stack) {
		if (stack.isEmpty()) {
			return -1;
		}
		if (stack.is(DataCenters.ENCRYPTED_DATA_DRIVE) || stack.is(DataCenters.ALCHEMICAL_WEIGHTS_DRIVE)) {
			return 0x00F0FF;
		}
		GearReforge reforge = GearReforge.of(stack);
		if (reforge != null) {
			return switch (reforge.rarity()) {
				case DIVINE -> 0x40FFFF;
				case MYTHIC -> 0xFF6EFF;
				case LEGENDARY -> 0xFFBD2E;
				case EPIC -> 0xB366FF;
				case RARE -> 0x5599FF;
				default -> 0x36E076;
			};
		}
		RolledStats rolled = RolledStats.of(stack);
		if (rolled != null) {
			return switch (rolled.tier()) {
				case MYTHIC -> 0xFFBD2E;
				case EPIC -> 0xE57BFF;
				case RARE -> 0x54E5FF;
				default -> 0x36E076;
			};
		}
		Rarity rarity = stack.getOrDefault(DataComponents.RARITY, Rarity.COMMON);
		if (rarity == Rarity.EPIC) {
			return 0xFF6EFF;
		}
		if (rarity == Rarity.RARE) {
			return 0x47D8FF;
		}
		return -1;
	}

	private static Tag classify(LivingEntity target) {
		if (target instanceof EvilBane.Wary) {
			return new Tag("WEAK: SILVER", 0xD4ECFF);
		}
		if (NeuralTargets.isBoss(target) || target instanceof RogueMainframeEntity || target.getMaxHealth() >= 150.0f) {
			return new Tag("BOSS", 0xFF3352);
		}
		if (target.is(HolyLight.HOLY_VULNERABLE)) {
			return new Tag("WEAK: HOLY", 0xFFD86B);
		}
		if (isMechanical(target)) {
			return new Tag("MECHANICAL", 0xFFBD2E);
		}
		if (target.is(EntityTypeTags.UNDEAD)) {
			return new Tag("UNDEAD", 0xD08CFF);
		}
		if (target.is(EntityTypeTags.ARTHROPOD)) {
			return new Tag("ARTHROPOD", 0x9BE84E);
		}
		if (target.fireImmune()) {
			return new Tag("FIREPROOF", 0xFF7B3B);
		}
		if (target instanceof Enemy) {
			return new Tag("HOSTILE", 0xFF5A6B);
		}
		return new Tag("NEUTRAL", 0x8CF2B5);
	}

	private static boolean isMechanical(LivingEntity target) {
		if (target instanceof RogueMainframeEntity || target instanceof ComputeDroneEntity || target instanceof IronGolem) {
			return true;
		}
		String path = BuiltInRegistries.ENTITY_TYPE.getKey(target.getType()).getPath();
		return path.contains("cathode") || path.contains("drone") || path.contains("turret") || path.contains("mech")
				|| path.contains("mainframe") || path.contains("scrap_king") || path.contains("overlord")
				|| path.contains("automaton") || path.contains("sentinel") || path.contains("bot");
	}
}
