package com.jheinz.tomyen.boss.matriarch;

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
import com.jheinz.tomyen.fishing.catfish.GiantCatfishes;

/**
 * Tier 2 Aquatic/Fishing Boss: the Dread Catfish Matriarch ({@link DreadCatfishMatriarch}),
 * its pressurized brine sludge projectile ({@link AbyssalBrineProjectile}), its signature
 * trophy drop ({@link #MATRIARCH_LANTERN_TROPHY}), and its spawn egg.
 */
public final class MatriarchBoss {
	public static final EntityType<DreadCatfishMatriarch> DREAD_CATFISH_MATRIARCH = entity("dread_catfish_matriarch",
			EntityType.Builder.of(DreadCatfishMatriarch::new, MobCategory.MONSTER)
					.sized(2.0f, 1.35f)
					.eyeHeight(0.75f)
					.clientTrackingRange(10)
					.notInPeaceful());

	public static final EntityType<AbyssalBrineProjectile> ABYSSAL_BRINE = entity("abyssal_brine",
			EntityType.Builder.<AbyssalBrineProjectile>of(AbyssalBrineProjectile::new, MobCategory.MISC)
					.noLootTable()
					.sized(0.55f, 0.55f)
					.clientTrackingRange(8)
					.updateInterval(4));

	/** Signature trophy dropped on killing the Dread Catfish Matriarch; mounts on a Boss Trophy Stand. */
	public static final Item MATRIARCH_LANTERN_TROPHY = item("matriarch_lantern_trophy",
			TrophyItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.RARE));

	public static final Item DREAD_CATFISH_MATRIARCH_SPAWN_EGG = item("dread_catfish_matriarch_spawn_egg",
			SpawnEggItem::new, new Item.Properties().spawnEgg(DREAD_CATFISH_MATRIARCH));

	private MatriarchBoss() {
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
		FabricDefaultAttributeRegistry.register(DREAD_CATFISH_MATRIARCH, DreadCatfishMatriarch.createAttributes());
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.SPAWN_EGGS)
				.register(output -> output.insertAfter(GiantCatfishes.GIANT_CATFISH_SPAWN_EGG, DREAD_CATFISH_MATRIARCH_SPAWN_EGG));
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.INGREDIENTS)
				.register(output -> output.insertAfter(GiantCatfishes.CATFISH_WHISKER, MATRIARCH_LANTERN_TROPHY));
	}

	/** Boss trophy item with lore and Boss Trophy Stand mount hint (auto-wrapped by TooltipWrapper). */
	private static final class TrophyItem extends Item {
		TrophyItem(Properties properties) {
			super(properties);
		}

		@Override
		public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
				Consumer<Component> tooltip, TooltipFlag flag) {
			tooltip.accept(Component.translatable("tooltip.tomyen.matriarch_lantern_trophy")
					.withStyle(ChatFormatting.AQUA));
			tooltip.accept(Component.translatable("tooltip.tomyen.matriarch_lantern_trophy.mount")
					.withStyle(ChatFormatting.GRAY));
		}
	}
}
