package com.jheinz.tomyen.client.arsenal.heavy;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.arsenal.heavy.GlacierPikeItem;
import com.jheinz.tomyen.arsenal.heavy.SlagBreakerMaulItem;
import com.jheinz.tomyen.arsenal.heavy.StarCleaverItem;
import com.jheinz.tomyen.arsenal.heavy.TectonicSawAxeItem;

/**
 * Client-side visual polish for the 5 Heavy Weapons: subtle responsive local aura particles while holding a maxed
 * Star-Cleaver, charging the Slag-Breaker Maul, rocket-charging the Glacier Pike, or revving the Tectonic Saw-Axe.
 */
public final class HeavyWeaponsClient {
	private HeavyWeaponsClient() {
	}

	public static void initialize() {
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			if (client.level != null && !client.isPaused()) {
				tick(client, client.level);
			}
		});
	}

	private static void tick(Minecraft minecraft, ClientLevel level) {
		long time = level.getGameTime();
		for (AbstractClientPlayer player : level.players()) {
			if (player.isRemoved()) {
				continue;
			}
			ItemStack held = player.getMainHandItem();

			// Max-charged Star-Cleaver emits gentle cosmic end-rod glints
			if (held.getItem() instanceof StarCleaverItem && StarCleaverItem.getCharge(held) >= StarCleaverItem.MAX_GRAVITY_CHARGE
					&& time % 4 == 0) {
				double a = time * 0.25;
				level.addParticle(ParticleTypes.END_ROD,
						player.getX() + Math.cos(a) * 0.75,
						player.getY() + 1.05 + Math.sin(a * 1.5) * 0.25,
						player.getZ() + Math.sin(a) * 0.75,
						0.0, 0.02, 0.0);
			}

			if (!player.isUsingItem()) {
				continue;
			}
			ItemStack using = player.getUseItem();
			if (using.getItem() instanceof SlagBreakerMaulItem && time % 2 == 0) {
				level.addParticle(ParticleTypes.FLAME,
						player.getX() + (level.getRandom().nextDouble() - 0.5) * 1.1,
						player.getY() + 0.9 + level.getRandom().nextDouble() * 0.6,
						player.getZ() + (level.getRandom().nextDouble() - 0.5) * 1.1,
						0.0, 0.06, 0.0);
			} else if (using.getItem() instanceof GlacierPikeItem) {
				Vec3 back = player.getLookAngle().scale(-0.5);
				level.addParticle(ParticleTypes.SNOWFLAKE,
						player.getX() + back.x + (level.getRandom().nextDouble() - 0.5) * 0.6,
						player.getY() + 0.8 + level.getRandom().nextDouble() * 0.5,
						player.getZ() + back.z + (level.getRandom().nextDouble() - 0.5) * 0.6,
						back.x * 0.2, 0.02, back.z * 0.2);
			} else if (using.getItem() instanceof TectonicSawAxeItem && time % 2 == 0) {
				Vec3 tip = player.getEyePosition().add(player.getLookAngle().scale(1.6)).add(0.0, -0.25, 0.0);
				level.addParticle(ParticleTypes.CRIT,
						tip.x + (level.getRandom().nextDouble() - 0.5) * 0.4,
						tip.y + (level.getRandom().nextDouble() - 0.5) * 0.4,
						tip.z + (level.getRandom().nextDouble() - 0.5) * 0.4,
						(level.getRandom().nextDouble() - 0.5) * 0.18,
						0.08,
						(level.getRandom().nextDouble() - 0.5) * 0.18);
			}
		}
	}
}
