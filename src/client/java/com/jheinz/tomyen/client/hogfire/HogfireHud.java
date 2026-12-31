package com.jheinz.tomyen.client.hogfire;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;

import com.jheinz.tomyen.client.minigun.MinigunHud;
import com.jheinz.tomyen.hogfire.AirForceCraft;
import com.jheinz.tomyen.hogfire.AirForceRole;
import com.jheinz.tomyen.hogfire.Hogfire;
import com.jheinz.tomyen.hogfire.HogfireFlight;
import com.jheinz.tomyen.minigun.MinigunState;
import com.jheinz.tomyen.minigun.RotaryGun;

/**
 * Flight panel for both {@link Hogfire} pigs and {@link AirForceCraft} Hogfire Air Force aircraft:
 * fuel gauge with minutes left, throttle bar, airspeed, altitude, afterburner indicator, stall warning,
 * Fae Dust timer, and aircraft-specific weapon telemetry (Bomb Bay, Twin Darts, Twin Miniguns, or Gun Mount).
 */
public final class HogfireHud {
	private static final int WIDTH = 182;
	private static final int HEIGHT = 24;
	private static final int BOTTOM_OFFSET = 62;
	private static final int BACK = 0xA0101418;
	private static final int FRAME = 0xFF5A6470;
	private static final int TEXT = 0xFFE6EDF3;
	private static final int DIM = 0xFF8B98A5;
	private static final int FUEL = 0xFFFFB13B;
	private static final int THROTTLE = 0xFF59C3FF;
	private static final int WARNING = 0xFFFF4A3D;
	private static final int AFTERBURNER = 0xFF7DA8FF;
	private static final int BAR_BACK = 0xFF2A3038;
	private static final int FAE = 0xFFE7A8FF;
	private static final int READY = 0xFF5CE68A;
	private static final int GOLD = 0xFFFFD254;
	private static final int STRIP_HEIGHT = 12;

	private HogfireHud() {
	}

	public static void extract(GuiGraphicsExtractor graphics, DeltaTracker delta) {
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.player == null) {
			return;
		}
		if (minecraft.player.getVehicle() instanceof Hogfire hogfire && hogfire.pilot() == minecraft.player) {
			drawHogfire(graphics, minecraft, hogfire);
		} else if (minecraft.player.getVehicle() instanceof AirForceCraft craft && craft.pilot() == minecraft.player) {
			drawAirForce(graphics, minecraft, craft);
		}
	}

	private static void drawHogfire(GuiGraphicsExtractor graphics, Minecraft minecraft, Hogfire hogfire) {
		Font font = minecraft.font;
		boolean blink = Util.getMillis() % 500 < 250;
		int x0 = graphics.guiWidth() / 2 - WIDTH / 2;
		int y1 = graphics.guiHeight() - BOTTOM_OFFSET, y0 = y1 - HEIGHT;

		drawCorePanel(graphics, font, x0, y0, hogfire.fuel(), hogfire.throttle(), hogfire.airspeed(),
				hogfire.getY(), hogfire.afterburner(), HogfireFlight.burnFactor(hogfire), blink);

		if (hogfire.hasGunMount() || hogfire.faeLight()) {
			y0 -= STRIP_HEIGHT;
			stripHogfire(graphics, font, minecraft, hogfire, x0, y0, blink);
		}

		boolean stalling = !hogfire.onGround() && !hogfire.isInWater() && hogfire.airspeed() < HogfireFlight.stallSpeed(hogfire);
		drawStatusBanner(graphics, font, y0, stalling, hogfire.afterburner(), hogfire.fuel() <= 0, blink);
	}

	private static void drawAirForce(GuiGraphicsExtractor graphics, Minecraft minecraft, AirForceCraft craft) {
		Font font = minecraft.font;
		boolean blink = Util.getMillis() % 500 < 250;
		int x0 = graphics.guiWidth() / 2 - WIDTH / 2;
		int y1 = graphics.guiHeight() - BOTTOM_OFFSET, y0 = y1 - HEIGHT;

		drawCorePanel(graphics, font, x0, y0, craft.fuel(), craft.throttle(), craft.airspeed(),
				craft.getY(), craft.afterburner(), HogfireFlight.burnFactor(craft), blink);

		if (craft.canFireWeapon() || craft.faeLight()) {
			y0 -= STRIP_HEIGHT;
			stripAirForce(graphics, font, minecraft, craft, x0, y0, blink);
		}

		// Aircraft role badge above the panel
		Component badge = Component.translatable(craft.role().hudBadgeKey());
		int bw = font.width(badge) + 8;
		int cx = graphics.guiWidth() / 2;
		graphics.fill(cx - bw / 2, y0 - 11, cx + bw / 2, y0 - 1, BACK);
		graphics.centeredText(font, badge, cx, y0 - 10, GOLD);
		y0 -= 11;

		boolean stalling = !craft.onGround() && !craft.isInWater() && craft.airspeed() < HogfireFlight.stallSpeed(craft);
		drawStatusBanner(graphics, font, y0, stalling, craft.afterburner(), craft.fuel() <= 0, blink);
	}

	private static void drawCorePanel(GuiGraphicsExtractor graphics, Font font, int x0, int y0, int fuelAmt,
			float throttle, float airspeed, double altitude, boolean afterburner, float burnFactor, boolean blink) {
		int x1 = x0 + WIDTH, y1 = y0 + HEIGHT;
		graphics.fill(x0, y0, x1, y1, BACK);
		graphics.outline(x0, y0, WIDTH, HEIGHT, FRAME);

		float fuel = (float) fuelAmt / HogfireFlight.MAX_FUEL;
		boolean low = fuel < 0.1f;
		graphics.text(font, Component.translatable("hud.tomyen.hogfire.fuel"), x0 + 4, y0 + 3, DIM, false);
		bar(graphics, x0 + 4, y0 + 14, 56, fuel, low && blink ? WARNING : FUEL);
		float burn = (throttle + (afterburner ? HogfireFlight.AFTERBURNER_BURN : 0.0f)) * burnFactor;
		if (burn > 0.0f && fuelAmt > 0) {
			int seconds = (int) (fuelAmt / burn / 20.0f);
			String left = seconds / 60 + ":" + String.format("%02d", seconds % 60);
			graphics.text(font, left, x0 + 60 - font.width(left), y0 + 3, low ? WARNING : TEXT, false);
		}

		graphics.text(font, Component.translatable("hud.tomyen.hogfire.throttle"), x0 + 66, y0 + 3, DIM, false);
		bar(graphics, x0 + 66, y0 + 14, 42, throttle, THROTTLE);
		String percent = Mth.floor(throttle * 100.0f) + "%";
		graphics.text(font, percent, x0 + 108 - font.width(percent), y0 + 3, TEXT, false);

		int speed = Math.round(airspeed * 20.0f);
		graphics.text(font, Component.translatable("hud.tomyen.hogfire.speed", speed), x0 + 114, y0 + 3, TEXT, false);
		graphics.text(font, Component.translatable("hud.tomyen.hogfire.altitude", Mth.floor(altitude)), x0 + 114, y0 + 13, TEXT, false);
		if (afterburner) {
			graphics.fill(x1 - 9, y0 + 3, x1 - 4, y0 + 8, AFTERBURNER);
			graphics.fill(x1 - 9, y0 + 3, x1 - 4, y0 + 4, 0xFFFFFFFF);
		}
	}

	private static void drawStatusBanner(GuiGraphicsExtractor graphics, Font font, int y0, boolean stalling,
			boolean afterburner, boolean outOfFuel, boolean blink) {
		if (stalling && blink) {
			Component stall = Component.translatable("hud.tomyen.hogfire.stall");
			int w = font.width(stall) + 8;
			graphics.fill(graphics.guiWidth() / 2 - w / 2, y0 - 14, graphics.guiWidth() / 2 + w / 2, y0 - 2, WARNING);
			graphics.centeredText(font, stall, graphics.guiWidth() / 2, y0 - 12, 0xFFFFFFFF);
		} else if (afterburner) {
			graphics.centeredText(font, Component.translatable("hud.tomyen.hogfire.afterburner"), graphics.guiWidth() / 2, y0 - 11, AFTERBURNER);
		} else if (outOfFuel) {
			graphics.centeredText(font, Component.translatable("hud.tomyen.hogfire.gliding"), graphics.guiWidth() / 2, y0 - 11, FUEL);
		}
	}

	private static void stripHogfire(GuiGraphicsExtractor graphics, Font font, Minecraft minecraft, Hogfire hogfire, int x0, int y0, boolean blink) {
		graphics.fill(x0, y0, x0 + WIDTH, y0 + STRIP_HEIGHT + 1, BACK);
		graphics.outline(x0, y0, WIDTH, STRIP_HEIGHT + 1, FRAME);
		if (hogfire.hasGunMount()) {
			MinigunState gun = hogfire.gunState();
			graphics.text(font, Component.translatable("hud.tomyen.hogfire.gun"), x0 + 4, y0 + 3, DIM, false);
			MinigunHud.heatBar(graphics, x0 + 26, y0 + 5, 40, gun);
			int rounds = RotaryGun.carried(minecraft.player);
			Component count = gun.overheated() ? Component.translatable("hud.tomyen.minigun.overheated")
					: Component.translatable("hud.tomyen.minigun.rounds", rounds);
			int colour = gun.overheated() ? (blink ? WARNING : DIM) : rounds == 0 && !minecraft.player.hasInfiniteMaterials() ? WARNING : TEXT;
			graphics.text(font, count, x0 + 70, y0 + 3, colour, false);
		}
		if (hogfire.faeLight()) {
			drawFaeTimer(graphics, font, x0, y0, hogfire.faeTicks());
		}
	}

	private static void stripAirForce(GuiGraphicsExtractor graphics, Font font, Minecraft minecraft, AirForceCraft craft, int x0, int y0, boolean blink) {
		graphics.fill(x0, y0, x0 + WIDTH, y0 + STRIP_HEIGHT + 1, BACK);
		graphics.outline(x0, y0, WIDTH, STRIP_HEIGHT + 1, FRAME);
		AirForceRole role = craft.role();
		if (role == AirForceRole.COW_BOMBER) {
			graphics.text(font, Component.translatable("hud.tomyen.air_force.bombs"), x0 + 4, y0 + 3, DIM, false);
			float readyFrac = 1.0f - (float) craft.weaponCooldown() / craft.weaponMaxCooldown();
			bar(graphics, x0 + 36, y0 + 4, 38, readyFrac, readyFrac >= 0.99f ? READY : FUEL);
			Component status = craft.hasGunMount()
					? Component.translatable("hud.tomyen.air_force.salvo")
					: Component.translatable(readyFrac >= 0.99f ? "hud.tomyen.air_force.ready" : "hud.tomyen.air_force.loading");
			graphics.text(font, status, x0 + 78, y0 + 3, craft.hasGunMount() ? GOLD : TEXT, false);
		} else if (role == AirForceRole.CHICKEN_INTERCEPTOR) {
			graphics.text(font, Component.translatable("hud.tomyen.air_force.darts"), x0 + 4, y0 + 3, DIM, false);
			float readyFrac = 1.0f - (float) craft.weaponCooldown() / craft.weaponMaxCooldown();
			bar(graphics, x0 + 36, y0 + 4, 38, readyFrac, readyFrac >= 0.99f ? AFTERBURNER : FUEL);
			Component status = Component.translatable(craft.hasGunMount() ? "hud.tomyen.air_force.twin_rapid" : "hud.tomyen.air_force.air_bonus");
			graphics.text(font, status, x0 + 78, y0 + 3, craft.hasGunMount() ? GOLD : AFTERBURNER, false);
		} else if (craft.usesRotaryMinigun()) {
			MinigunState gun = craft.gunState();
			graphics.text(font, Component.translatable("hud.tomyen.hogfire.gun"), x0 + 4, y0 + 3, DIM, false);
			MinigunHud.heatBar(graphics, x0 + 26, y0 + 5, 40, gun);
			int rounds = RotaryGun.carried(minecraft.player);
			Component count;
			int colour;
			if (gun.overheated()) {
				count = Component.translatable("hud.tomyen.minigun.overheated");
				colour = blink ? WARNING : DIM;
			} else if (role == AirForceRole.HORSE_GUNSHIP && rounds == 0 && !minecraft.player.hasInfiniteMaterials()) {
				count = Component.translatable("hud.tomyen.air_force.brass_feed");
				colour = GOLD;
			} else {
				count = Component.translatable("hud.tomyen.minigun.rounds", rounds);
				colour = rounds == 0 && !minecraft.player.hasInfiniteMaterials() ? WARNING : TEXT;
			}
			graphics.text(font, count, x0 + 70, y0 + 3, colour, false);
		}
		if (craft.faeLight()) {
			drawFaeTimer(graphics, font, x0, y0, craft.faeTicks());
		}
	}

	private static void drawFaeTimer(GuiGraphicsExtractor graphics, Font font, int x0, int y0, int faeTicks) {
		int seconds = faeTicks / 20;
		String left = seconds / 60 + ":" + String.format("%02d", seconds % 60);
		Component fae = Component.translatable("hud.tomyen.hogfire.fae", left);
		graphics.text(font, fae, x0 + WIDTH - 4 - font.width(fae), y0 + 3, FAE, false);
	}

	private static void bar(GuiGraphicsExtractor graphics, int x, int y, int width, float fill, int colour) {
		graphics.fill(x, y, x + width, y + 5, BAR_BACK);
		int filled = Mth.ceil(Mth.clamp(fill, 0.0f, 1.0f) * width);
		if (filled > 0) {
			graphics.fill(x, y, x + filled, y + 5, colour);
			graphics.fill(x, y, x + filled, y + 1, 0x40FFFFFF);
		}
	}
}
