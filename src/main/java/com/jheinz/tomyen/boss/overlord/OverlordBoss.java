package com.jheinz.tomyen.boss.overlord;

import java.util.function.Consumer;
import java.util.function.Function;

import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import com.jheinz.tomyen.MyMod;

/**
 * Tier 2.5 Industrial Tech Mini-Boss: the Skullcrane Overlord ({@code tomyen:skullcrane_overlord}), its high-velocity
 * crimson optic laser bolts ({@link OverlordLaserBolt}), its mountable trophy drop ({@link #OVERLORD_OPTIC_TROPHY}),
 * and its creative spawn egg.
 */
public final class OverlordBoss {
	public static final EntityType<SkullcraneOverlord> SKULLCRANE_OVERLORD = entity("skullcrane_overlord",
			EntityType.Builder.of(SkullcraneOverlord::new, MobCategory.MONSTER)
					.sized(1.65f, 2.65f)
					.eyeHeight(1.75f)
					.clientTrackingRange(12)
					.notInPeaceful());

	public static final EntityType<OverlordLaserBolt> OVERLORD_LASER_BOLT = entity("overlord_laser_bolt",
			EntityType.Builder.<OverlordLaserBolt>of(OverlordLaserBolt::new, MobCategory.MISC)
					.noLootTable()
					.noSummon()
					.fireImmune()
					.sized(0.45f, 0.45f)
					.clientTrackingRange(10)
					.updateInterval(1));

	public static final Item OVERLORD_OPTIC_TROPHY = item("overlord_optic_trophy",
			properties -> new Item(properties) {
				@Override
				public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
						Consumer<Component> tooltip, TooltipFlag flag) {
					tooltip.accept(Component.translatable("tooltip.tomyen.overlord_optic_trophy.lore")
							.withStyle(ChatFormatting.GOLD));
					tooltip.accept(Component.translatable("tooltip.tomyen.overlord_optic_trophy.mount")
							.withStyle(ChatFormatting.AQUA));
				}
			},
			new Item.Properties().stacksTo(1).rarity(Rarity.RARE));

	public static final Item SKULLCRANE_OVERLORD_SPAWN_EGG = item("skullcrane_overlord_spawn_egg",
			SpawnEggItem::new, new Item.Properties().spawnEgg(SKULLCRANE_OVERLORD));

	private OverlordBoss() {
	}

	private static <T extends Entity> EntityType<T> entity(String name, EntityType.Builder<T> builder) {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, MyMod.id(name));
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
	}

	private static Item item(String name, Function<Item.Properties, Item> factory, Item.Properties properties) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, MyMod.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(properties.setId(key)));
	}

	public static void initialize() {
		FabricDefaultAttributeRegistry.register(SKULLCRANE_OVERLORD, SkullcraneOverlord.createAttributes());

		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.SPAWN_EGGS)
				.register(output -> output.insertAfter(Items.IRON_GOLEM_SPAWN_EGG, SKULLCRANE_OVERLORD_SPAWN_EGG));
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.INGREDIENTS)
				.register(output -> output.insertAfter(Items.NETHER_STAR, OVERLORD_OPTIC_TROPHY));
	}
}
