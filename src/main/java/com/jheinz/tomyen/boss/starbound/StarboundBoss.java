package com.jheinz.tomyen.boss.starbound;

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
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import com.jheinz.tomyen.MyMod;

/**
 * Tier 3.5 Boss: the Starbound Core ({@code tomyen:starbound_core}), its cosmic shard projectile
 * ({@code tomyen:star_shard}), its signature epic trophy ({@code tomyen:starbound_gyro_trophy}),
 * and its spawn egg ({@code tomyen:starbound_core_spawn_egg}).
 */
public final class StarboundBoss {
	public static final EntityType<StarboundCore> STARBOUND_CORE = entity("starbound_core",
			EntityType.Builder.of(StarboundCore::new, MobCategory.MONSTER)
					.sized(2.2f, 2.6f)
					.eyeHeight(1.3f)
					.fireImmune()
					.clientTrackingRange(14)
					.notInPeaceful());

	public static final EntityType<StarShardProjectile> STAR_SHARD = entity("star_shard",
			EntityType.Builder.<StarShardProjectile>of(StarShardProjectile::new, MobCategory.MISC)
					.noLootTable()
					.sized(0.55f, 0.55f)
					.fireImmune()
					.clientTrackingRange(10)
					.updateInterval(2));

	public static final Item STARBOUND_GYRO_TROPHY = item("starbound_gyro_trophy",
			props -> new Item(props) {
				@Override
				public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
						Consumer<Component> tooltip, TooltipFlag flag) {
					tooltip.accept(Component.translatable("tooltip.tomyen.starbound_gyro_trophy.tier")
							.withStyle(ChatFormatting.LIGHT_PURPLE));
					tooltip.accept(Component.translatable("tooltip.tomyen.starbound_gyro_trophy.stand")
							.withStyle(ChatFormatting.GRAY));
				}
			},
			new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());

	public static final Item STARBOUND_CORE_SPAWN_EGG = item("starbound_core_spawn_egg", SpawnEggItem::new,
			new Item.Properties().spawnEgg(STARBOUND_CORE));

	private StarboundBoss() {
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
		FabricDefaultAttributeRegistry.register(STARBOUND_CORE, StarboundCore.createAttributes());
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.SPAWN_EGGS)
				.register(output -> output.accept(STARBOUND_CORE_SPAWN_EGG));
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.INGREDIENTS)
				.register(output -> output.accept(STARBOUND_GYRO_TROPHY));
	}
}
