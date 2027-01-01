package com.jheinz.tomyen;

import net.fabricmc.api.ModInitializer;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.jheinz.tomyen.accountant.Accountants;
import com.jheinz.tomyen.alien.Aliens;
import com.jheinz.tomyen.bank.Banking;
import com.jheinz.tomyen.bathtub.Bathtubs;
import com.jheinz.tomyen.bigredboots.BigRedBoots;
import com.jheinz.tomyen.bloomery.Bloomery;
import com.jheinz.tomyen.cathode.CathodeWalkers;
import com.jheinz.tomyen.detector.Detectors;
import com.jheinz.tomyen.fae.Fae;
import com.jheinz.tomyen.fishgun.FishGuns;
import com.jheinz.tomyen.leafblower.LeafBlowers;
import com.jheinz.tomyen.fishing.Fishing;
import com.jheinz.tomyen.hag.BogHags;
import com.jheinz.tomyen.herbalism.Herbalism;
import com.jheinz.tomyen.dragonscale.Dragonscales;
import com.jheinz.tomyen.fishing.fish.FishEntities;
import com.jheinz.tomyen.fishing.fish.Fishes;
import com.jheinz.tomyen.fishing.josh.Josh;
import com.jheinz.tomyen.drill.Drills;
import com.jheinz.tomyen.hogfire.Hogfires;
import com.jheinz.tomyen.industry.Industry;
import com.jheinz.tomyen.neuralink.NeuralCore;
import com.jheinz.tomyen.neuralink.NeuralinkEffects;
import com.jheinz.tomyen.energy.EnergyWeapons;
import com.jheinz.tomyen.exoskeleton.ExoSockets;
import com.jheinz.tomyen.exoskeleton.ExoskeletonEffects;
import com.jheinz.tomyen.froststeel.Froststeel;
import com.jheinz.tomyen.froststeel.GlacialFroststeel;
import com.jheinz.tomyen.launcher.Launchers;
import com.jheinz.tomyen.meteorite.Meteorites;
import com.jheinz.tomyen.lmg.MachineGuns;
import com.jheinz.tomyen.napalm.Napalm;
import com.jheinz.tomyen.minigun.Miniguns;
import com.jheinz.tomyen.longsword.LongSwords;
import com.jheinz.tomyen.magmasteel.Magmasteel;
import com.jheinz.tomyen.mech.Mechs;
import com.jheinz.tomyen.shotgun.Shotguns;
import com.jheinz.tomyen.shoddy.ShoddyGuns;
import com.jheinz.tomyen.shrimp.Shrimps;
import com.jheinz.tomyen.moose.Mooses;
import com.jheinz.tomyen.fishing.catfish.GiantCatfishes;
import com.jheinz.tomyen.snowwarden.SnowWardens;
import com.jheinz.tomyen.gunsmith.Gunsmith;
import com.jheinz.tomyen.powerarmor.PowerArmors;
import com.jheinz.tomyen.schnozzle.Schnozzles;
import com.jheinz.tomyen.skullcrane.Skullcranes;
import com.jheinz.tomyen.soul.Souls;
import com.jheinz.tomyen.silver.Silver;
import com.jheinz.tomyen.tank.Tanks;
import com.jheinz.tomyen.tungsten.Tungsten;
import com.jheinz.tomyen.uranium.Uranium;
import com.jheinz.tomyen.voidsteel.Voidsteel;
import com.jheinz.tomyen.werewolf.Werewolves;
import com.jheinz.tomyen.boar.Boars;
import com.jheinz.tomyen.banana.Bananas;
import com.jheinz.tomyen.banshee.Banshees;
import com.jheinz.tomyen.station.ModMenus;
import com.jheinz.tomyen.scarecrow.Scarecrows;
import com.jheinz.tomyen.gnome.Gnomes;
import com.jheinz.tomyen.crow.Crows;
import com.jheinz.tomyen.survival.Survival;
import com.jheinz.tomyen.scrapbench.ScrapBench;
import com.jheinz.tomyen.blueprint.Blueprints;
import com.jheinz.tomyen.starforge.StarForge;
import com.jheinz.tomyen.sodajetpack.SodaJetpacks;
import com.jheinz.tomyen.tvhelmet.TvHelmets;
import com.jheinz.tomyen.trombone.Trombones;
import com.jheinz.tomyen.gravedigger.GraveDiggers;
import com.jheinz.tomyen.fusion.Fusions;
import com.jheinz.tomyen.isle.Isle;
import com.jheinz.tomyen.arsenal.techa.TechWeaponsA;
import com.jheinz.tomyen.fusion.gear.FusionGear;

public class MyMod implements ModInitializer {
	public static final String MOD_ID = "tomyen";

	// This logger is used to write text to the console and the log file.
	// It is considered best practice to use your mod id as the logger's name.
	// That way, it's clear which mod wrote info, warnings, and errors.
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		// This code runs as soon as Minecraft is in a mod-load-ready state.
		// However, some things (like resources) may still be uninitialized.
		// Proceed with mild caution.

		ModComponents.initialize();
		ModSounds.initialize();
		ModParticles.initialize();
		ModEffects.initialize();
		GearNightVision.initialize();
		ModItems.initialize();
		ModCreativeTabs.initialize();
		ModBlocks.initialize();
		Industry.initialize();
		Magmasteel.initialize();
		Bloomery.initialize();
		Souls.initialize();
		Silver.initialize();
		Tungsten.initialize();
		Uranium.initialize();
		Dragonscales.initialize();
		Meteorites.initialize();
		Drills.initialize();
		Froststeel.initialize();
		GlacialFroststeel.initialize();
		Voidsteel.initialize();
		Hogfires.initialize();
		ModEntities.initialize();
		ModMenus.initialize();
		ModNetworking.initialize();
		BurstFire.initialize();
		GunOffhand.initialize();
		NeuralinkEffects.initialize();
		ExoskeletonEffects.initialize();
		ExoSockets.initialize();
		Tanks.initialize();
		Launchers.initialize();
		Shotguns.initialize();
		ShoddyGuns.initialize();
		Gunsmith.initialize();
		MachineGuns.initialize();
		Napalm.initialize();
		Miniguns.initialize();
		LongSwords.initialize();
		Banking.initialize();
		Accountants.initialize();
		NeuralCore.initialize();
		PowerArmors.initialize();
		Mechs.initialize();
		Schnozzles.initialize();
		Skullcranes.initialize();
		CathodeWalkers.initialize();
		Werewolves.initialize();
		Banshees.initialize();
		Bananas.initialize();
		BigRedBoots.initialize();
		TvHelmets.initialize();
		SodaJetpacks.initialize();
		EnergyWeapons.initialize();
		Aliens.initialize();
		Fishes.initialize();
		FishEntities.initialize();
		Fishing.initialize();
		Josh.initialize();
		Detectors.initialize();
		Survival.initialize();
		Scarecrows.initialize();
		Gnomes.initialize();
		ScrapBench.initialize();
		Blueprints.initialize();
		StarForge.initialize();
		Herbalism.initialize();
		BogHags.initialize();
		FishGuns.initialize();
		LeafBlowers.initialize();
		Trombones.initialize();
		Shrimps.initialize();
		GraveDiggers.initialize();
		Boars.initialize();
		Mooses.initialize();
		Crows.initialize();
		GiantCatfishes.initialize();
		SnowWardens.initialize();
		Bathtubs.initialize();
		Fusions.initialize();
		Isle.initialize();
		com.jheinz.tomyen.fusion.melee.MeleeFusions.initialize();
		FusionGear.initialize();
		com.jheinz.tomyen.fusion.ranged.RangedFusions.initialize();
		com.jheinz.tomyen.datacenter.DataCenters.initialize();
		com.jheinz.tomyen.casino.Casinos.initialize();
		com.jheinz.tomyen.arsenal.heavy.HeavyWeapons.initialize();
		com.jheinz.tomyen.equipment.Equipment.initialize();
		TechWeaponsA.initialize();
		com.jheinz.tomyen.arsenal.techb.TechWeaponsB.initialize();
		com.jheinz.tomyen.arsenal.trick.TrickWeapons.initialize();
		com.jheinz.tomyen.boss.summoners.BossSummoners.initialize();
		com.jheinz.tomyen.boss.starbound.StarboundBoss.initialize();
		com.jheinz.tomyen.boss.crimson.CrimsonBoss.initialize();
		com.jheinz.tomyen.boss.drake.CinderDrakeBoss.initialize();
		com.jheinz.tomyen.wyvern.Wyverns.initialize();
		com.jheinz.tomyen.boss.slag.SlagColossusBoss.initialize();
		com.jheinz.tomyen.boss.overlord.OverlordBoss.initialize();
		com.jheinz.tomyen.boss.matriarch.MatriarchBoss.initialize();
		com.jheinz.tomyen.boss.scrap.ScrapKingBoss.initialize();
		com.jheinz.tomyen.mobs.fae.FaeMobs.initialize();
		com.jheinz.tomyen.mobs.machines.RogueMachines.initialize();
		com.jheinz.tomyen.mobs.alien.AlienMobs.initialize();
		com.jheinz.tomyen.mobs.uranium.UraniumMobs.initialize();
		com.jheinz.tomyen.worldevents.WorldEvents.initialize();
		com.jheinz.tomyen.casino.slot.SlotMachines.initialize();
		com.jheinz.tomyen.danceoff.DanceOff.initialize();
		com.jheinz.tomyen.wacky.WackyMachines.initialize();
		linkBlockItems();
	}

	/**
	 * Registering a {@link BlockItem} straight into the item registry skips vanilla's block-to-item link, which
	 * leaves {@code block.asItem()} as air (breaking pick-block and creative tab entries). Link every mod block item
	 * that's missing one.
	 */
	private static void linkBlockItems() {
		for (Item item : BuiltInRegistries.ITEM) {
			if (item instanceof BlockItem blockItem && MOD_ID.equals(BuiltInRegistries.ITEM.getKey(item).getNamespace())
					&& !Item.BY_BLOCK.containsKey(blockItem.getBlock())) {
				blockItem.registerBlocks(Item.BY_BLOCK, item);
			}
		}
		Fae.initialize();
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}
