package com.jheinz.tomyen.client.danceoff;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

import com.jheinz.tomyen.danceoff.DanceOff;
import com.jheinz.tomyen.danceoff.DanceOffNetworking;

/**
 * 8-beat escalating rhythm minigame styled directly after the TOMYEN Fishing QTE bar ({@code StrikeMinigame}).
 * A glowing musical cursor sweeps across the bar; press Right-Click, Left-Click, or Space/Jump inside the
 * Emerald GOOD zone (+1) or centered Gold PERFECT core (+2)!
 */
final class DanceOffMinigame {
	static final int INTRO_TICKS = 8;
	private static final int BEAT_TIMEOUT_TICKS = 55;
	private static final int LOCKOUT_TICKS = 5;

	static final int TRACK = 0xFF16202A;
	static final int TRACK_EDGE = 0xFF2C3B49;
	static final int EMERALD = 0xFF3FB56F;
	static final int EMERALD_LIGHT = 0xFF7FE0A3;
	static final int GOLD = 0xFFF2C144;
	static final int GOLD_LIGHT = 0xFFFFF0A6;
	static final int RED = 0xFFC2453F;
	static final int RED_LIGHT = 0xFFFF7A70;
	static final int WHITE = 0xFFF4F7FA;

	final int sessionId;
	final int totalBeats;
	private final RandomSource random;
	final int[] grades;

	int age;
	int currentBeat;
	int score;
	int perfects;
	boolean finished;

	private float cursor;
	private float cursorBefore;
	private int direction = 1;
	private float zone;
	private float zoneBefore;
	private float goodHalfWidth;
	private float perfectHalfWidth;
	private int beatTicks;
	private int lockout;
	private int hitFlash;
	private int lastGrade = -1;
	private float lastCursor = -1.0f;

	DanceOffMinigame(int sessionId, long seed, int totalBeats) {
		this.sessionId = sessionId;
		this.totalBeats = Math.max(1, totalBeats);
		this.random = RandomSource.create(seed);
		this.grades = new int[this.totalBeats];
		for (int i = 0; i < this.grades.length; i++) {
			this.grades[i] = -1;
		}
		this.cursor = 0.08f + random.nextFloat() * 0.12f;
		this.cursorBefore = this.cursor;
		setupBeat(0);
	}

	private void setupBeat(int beat) {
		float progress = beat / (float) Math.max(1, totalBeats - 1);
		goodHalfWidth = Mth.lerp(progress, 0.135f, 0.092f);
		perfectHalfWidth = goodHalfWidth * 0.44f;

		float margin = goodHalfWidth + 0.06f;
		float next = 0.5f;
		for (int tries = 0; tries < 20; tries++) {
			float candidate = margin + random.nextFloat() * (1.0f - 2.0f * margin);
			if (Math.abs(candidate - cursor) >= 0.24f) {
				next = candidate;
				break;
			}
		}
		zone = next;
		zoneBefore = next;
		beatTicks = 0;
	}

	private float currentSpeed() {
		float progress = currentBeat / (float) Math.max(1, totalBeats - 1);
		return Mth.lerp(progress, 0.032f, 0.056f);
	}

	float introProgress(float partial) {
		return Mth.clamp((age + partial) / INTRO_TICKS, 0.0f, 1.0f);
	}

	boolean running() {
		return !finished;
	}

	/** Advances one game tick. Returns the beat grade if a beat just resolved, or -1 if still sweeping. */
	int tick(int presses) {
		age++;
		if (hitFlash > 0) {
			hitFlash--;
		}
		if (finished || age <= INTRO_TICKS) {
			return -1;
		}

		cursorBefore = cursor;
		zoneBefore = zone;
		beatTicks++;

		// Sweep cursor back and forth with escalating tempo
		cursor += direction * currentSpeed();
		if (cursor > 1.0f) {
			cursor = 2.0f - cursor;
			direction = -1;
			DanceOffClient.localSound(SoundEvents.NOTE_BLOCK_HAT.value(), 0.35f, 1.15f);
		} else if (cursor < 0.0f) {
			cursor = -cursor;
			direction = 1;
			DanceOffClient.localSound(SoundEvents.NOTE_BLOCK_HAT.value(), 0.35f, 0.95f);
		}

		// Slight rhythmic zone sway on the final 3 beats for spice!
		if (currentBeat >= 5) {
			float sway = Mth.sin((age - INTRO_TICKS) * 0.14f) * 0.008f;
			float margin = goodHalfWidth + 0.03f;
			zone = Mth.clamp(zone + sway, margin, 1.0f - margin);
		}

		if (lockout > 0) {
			lockout--;
			return -1;
		}

		if (presses > 0) {
			return evaluatePress();
		}

		if (beatTicks >= BEAT_TIMEOUT_TICKS) {
			return resolveBeat(DanceOffNetworking.GRADE_MISS);
		}
		return -1;
	}

	private int evaluatePress() {
		float dist = Math.abs(cursor - zone);
		if (dist <= perfectHalfWidth) {
			return resolveBeat(DanceOffNetworking.GRADE_PERFECT);
		}
		if (dist <= goodHalfWidth) {
			return resolveBeat(DanceOffNetworking.GRADE_GOOD);
		}
		return resolveBeat(DanceOffNetworking.GRADE_MISS);
	}

	private int resolveBeat(int grade) {
		int beatDone = currentBeat;
		grades[beatDone] = grade;
		score += grade;
		if (grade == DanceOffNetworking.GRADE_PERFECT) {
			perfects++;
		}
		lastGrade = grade;
		lastCursor = cursor;
		hitFlash = 12;
		lockout = LOCKOUT_TICKS;

		DanceOffClient.sendBeat(sessionId, beatDone, grade);

		currentBeat++;
		if (currentBeat >= totalBeats) {
			finished = true;
		} else {
			setupBeat(currentBeat);
		}
		return grade;
	}

	void extract(GuiGraphicsExtractor graphics, Font font, int x, int y, int barWidth, float partial, float alpha) {
		int x1 = x + barWidth;
		int barTop = y + 3;
		int barBottom = y + 13;
		track(graphics, x, barTop, x1, barBottom, alpha);

		// Brief flash on hit or miss
		if (hitFlash > 0) {
			int flashColor = switch (lastGrade) {
				case DanceOffNetworking.GRADE_PERFECT -> GOLD_LIGHT;
				case DanceOffNetworking.GRADE_GOOD -> EMERALD_LIGHT;
				default -> RED;
			};
			graphics.fill(x, barTop, x1, barBottom, alpha(flashColor, alpha * (hitFlash / 24.0f)));
		}

		// Emerald GOOD zone + Gold PERFECT core!
		float z = Mth.lerp(partial, zoneBefore, zone);
		float gx0 = x + barWidth * (z - goodHalfWidth);
		float gx1 = x + barWidth * (z + goodHalfWidth);
		fillSmooth(graphics, gx0, barTop, gx1, barBottom, alpha(EMERALD, alpha));
		fillSmooth(graphics, gx0 + 1, barTop + 1, gx1 - 1, barTop + 3, alpha(EMERALD_LIGHT, alpha * 0.55f));

		float px0 = x + barWidth * (z - perfectHalfWidth);
		float px1 = x + barWidth * (z + perfectHalfWidth);
		fillSmooth(graphics, px0, barTop, px1, barBottom, alpha(GOLD, alpha));
		fillSmooth(graphics, px0 + 0.5f, barTop + 1, px1 - 0.5f, barTop + 3, alpha(GOLD_LIGHT, alpha * 0.85f));

		// Last strike line fading
		if (lastCursor >= 0.0f && hitFlash > 0) {
			float sx = x + barWidth * lastCursor;
			int col = lastGrade == DanceOffNetworking.GRADE_PERFECT ? GOLD_LIGHT
					: lastGrade == DanceOffNetworking.GRADE_GOOD ? EMERALD_LIGHT : RED_LIGHT;
			fillSmooth(graphics, sx - 0.75f, barTop - 2, sx + 0.75f, barBottom + 2, alpha(col, alpha * (hitFlash / 12.0f)));
		}

		// Glowing musical cursor
		float c = Mth.lerp(partial, cursorBefore, cursor);
		float cx = x + barWidth * c;
		float pulse = 0.82f + 0.18f * Mth.sin((age + partial) * 0.45f);
		int cursorColor = alpha(WHITE, alpha * pulse);
		int glowColor = alpha(GOLD_LIGHT, alpha * 0.65f * pulse);
		fillSmooth(graphics, cx - 2.0f, barTop - 2, cx + 2.0f, barBottom + 2, glowColor);
		fillSmooth(graphics, cx - 1.0f, barTop - 3, cx + 1.0f, barBottom + 3, cursorColor);
		fillSmooth(graphics, cx - 2.5f, barBottom + 2, cx + 2.5f, barBottom + 4, cursorColor);

		// 8 Beat Pips across the bottom
		int py = y + 20;
		float gap = 3.0f;
		float pipW = (barWidth - gap * (totalBeats - 1)) / (float) totalBeats;
		for (int i = 0; i < totalBeats; i++) {
			float bx = x + i * (pipW + gap);
			int col;
			if (grades[i] == DanceOffNetworking.GRADE_PERFECT) {
				col = GOLD;
			} else if (grades[i] == DanceOffNetworking.GRADE_GOOD) {
				col = EMERALD;
			} else if (grades[i] == DanceOffNetworking.GRADE_MISS) {
				col = RED;
			} else if (i == currentBeat && running()) {
				col = mix(TRACK_EDGE, WHITE, 0.5f + 0.5f * Mth.sin((age + partial) * 0.4f));
			} else {
				col = TRACK_EDGE;
			}
			fillSmooth(graphics, bx, py, bx + pipW, py + 4, alpha(col, alpha));
		}

		// Brief floating hit callout above bar
		if (hitFlash > 0 && running()) {
			Component label = switch (lastGrade) {
				case DanceOffNetworking.GRADE_PERFECT -> Component.translatable("hud.tomyen.dance_off.perfect");
				case DanceOffNetworking.GRADE_GOOD -> Component.translatable("hud.tomyen.dance_off.good");
				default -> Component.translatable("hud.tomyen.dance_off.miss");
			};
			int color = switch (lastGrade) {
				case DanceOffNetworking.GRADE_PERFECT -> GOLD_LIGHT;
				case DanceOffNetworking.GRADE_GOOD -> EMERALD_LIGHT;
				default -> RED_LIGHT;
			};
			float lift = (12 - hitFlash) * 0.45f;
			graphics.pose().pushMatrix();
			graphics.pose().translate(x + barWidth * 0.5f, barTop - 7 - lift);
			graphics.pose().scale(0.8f, 0.8f);
			graphics.centeredText(font, label, 0, 0, alpha(color, alpha * (hitFlash / 12.0f)));
			graphics.pose().popMatrix();
		}
	}

	int bodyHeight() {
		return 28;
	}

	static int alpha(int argb, float alpha) {
		int a = Math.round(((argb >>> 24) & 0xFF) * Mth.clamp(alpha, 0.0f, 1.0f));
		return (a << 24) | (argb & 0xFFFFFF);
	}

	static int mix(int a, int b, float t) {
		t = Mth.clamp(t, 0.0f, 1.0f);
		int out = 0;
		for (int shift = 0; shift <= 24; shift += 8) {
			int ca = (a >>> shift) & 0xFF;
			int cb = (b >>> shift) & 0xFF;
			out |= Math.round(ca + (cb - ca) * t) << shift;
		}
		return out;
	}

	static void track(GuiGraphicsExtractor graphics, int x0, int y0, int x1, int y1, float alpha) {
		graphics.fill(x0 - 1, y0 - 1, x1 + 1, y1 + 1, alpha(TRACK_EDGE, alpha));
		graphics.fill(x0, y0, x1, y1, alpha(TRACK, alpha));
	}

	static void fillSmooth(GuiGraphicsExtractor graphics, float x0, int y0, float x1, int y1, int color) {
		if (x1 <= x0) {
			return;
		}
		graphics.pose().pushMatrix();
		graphics.pose().translate(x0, 0.0f);
		graphics.pose().scale((x1 - x0) / 64.0f, 1.0f);
		graphics.fill(0, y0, 64, y1, color);
		graphics.pose().popMatrix();
	}

	int winThreshold() {
		return DanceOff.WIN_THRESHOLD;
	}
}
