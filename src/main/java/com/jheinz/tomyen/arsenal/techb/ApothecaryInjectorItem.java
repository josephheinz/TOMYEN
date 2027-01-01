package com.jheinz.tomyen.arsenal.techb;

import java.util.Optional;
import java.util.function.Consumer;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.hag.BogHags;
import com.jheinz.tomyen.herbalism.Herbalism;
import com.jheinz.tomyen.util.SkyblockTooltip;

/**
 * Apothecary Injector (Herbalism): brass-and-oak pressurized tonic dart rifle.
 * <ul>
 *   <li><b>Shift+Right-Click</b>: loads 8 charges (up to 12) from a brewed Kettle tea, herbal poultice/paste,
 *       or vanilla Potion in your offhand or inventory (returning empty glass bottles).</li>
 *   <li><b>Right-Click</b>: fires a fast glass-vial dart ({@link TonicDartEntity}) that heals &amp; buffs allies
 *       (players, villagers, tamed mobs) or damages &amp; debuffs hostiles. Even empty, fires default herbal darts!</li>
 * </ul>
 */
public class ApothecaryInjectorItem extends Item implements SkyblockTooltip.SkyblockItem {
	@Override
	public String skyblockCategory() {
		return "GADGET";
	}
	public static final int MAX_CHARGES = 12;
	public static final int LOAD_PER_BOTTLE = 8;
	private static final int FIRE_COOLDOWN = 10;

	public record InjectorLoad(String kind, int charges, Optional<PotionContents> potion) {
		public static final Codec<InjectorLoad> CODEC = RecordCodecBuilder.create(instance -> instance.group(
				Codec.STRING.fieldOf("kind").forGetter(InjectorLoad::kind),
				Codec.INT.fieldOf("charges").forGetter(InjectorLoad::charges),
				PotionContents.CODEC.optionalFieldOf("potion").forGetter(InjectorLoad::potion)
		).apply(instance, InjectorLoad::new));

		public static final StreamCodec<RegistryFriendlyByteBuf, InjectorLoad> STREAM_CODEC = StreamCodec.composite(
				ByteBufCodecs.STRING_UTF8, InjectorLoad::kind,
				ByteBufCodecs.VAR_INT, InjectorLoad::charges,
				ByteBufCodecs.optional(PotionContents.STREAM_CODEC), InjectorLoad::potion,
				InjectorLoad::new);

		public static final InjectorLoad DEFAULT = new InjectorLoad("herbal", 0, Optional.empty());

		public int colorRgb() {
			if (potion.isPresent()) {
				return potion.get().getColor();
			}
			return switch (kind) {
				case "anti_radiation_tea" -> 0x8CE04A;
				case "calming_tea" -> 0xF5DF8A;
				case "vigor_tonic" -> 0x5CE6B8;
				case "moonpetal_tea" -> 0x6BEBFF;
				case "hexbreaker_tea" -> 0xB873FF;
				case "yarrow_poultice" -> 0xFF8C94;
				case "wolfsbane_paste" -> 0x9B4FD9;
				default -> 0x3AD962;
			};
		}

		public Component displayLabel() {
			if ("potion".equals(kind) && potion.isPresent()) {
				return potion.get().getName("item.minecraft.potion.effect.");
			}
			return Component.translatable("tonic.tomyen." + kind);
		}
	}

	public ApothecaryInjectorItem(Properties properties) {
		super(properties);
	}

	public static InjectorLoad getLoad(ItemStack stack) {
		InjectorLoad load = stack.get(TechWeaponsB.INJECTOR_LOAD);
		return load != null && load.charges() > 0 ? load : InjectorLoad.DEFAULT;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (player.isShiftKeyDown()) {
			return tryLoadFromInventory(level, player, hand, stack);
		}
		if (level instanceof ServerLevel serverLevel) {
			InjectorLoad load = getLoad(stack);
			TonicDartEntity dart = new TonicDartEntity(serverLevel, player, load);
			Vec3 look = player.getLookAngle();
			dart.setPos(player.getX() + look.x * 0.6, player.getEyeY() - 0.1 + look.y * 0.4, player.getZ() + look.z * 0.6);
			dart.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0f, 2.5f, 0.8f);
			serverLevel.addFreshEntity(dart);

			if (load.charges() > 0 && !player.hasInfiniteMaterials()) {
				int next = load.charges() - 1;
				if (next <= 0) {
					stack.remove(TechWeaponsB.INJECTOR_LOAD);
				} else {
					stack.set(TechWeaponsB.INJECTOR_LOAD, new InjectorLoad(load.kind(), next, load.potion()));
				}
			}

			serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
					SoundEvents.CROSSBOW_SHOOT, SoundSource.PLAYERS, 0.7f, 1.45f);
			serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
					SoundEvents.BREWING_STAND_BREW, SoundSource.PLAYERS, 0.35f, 1.8f);
			serverLevel.sendParticles(new DustParticleOptions(load.colorRgb(), 0.9f),
					dart.getX(), dart.getY(), dart.getZ(), 6, 0.12, 0.12, 0.12, 0.02);
		}
		player.getCooldowns().addCooldown(stack, FIRE_COOLDOWN);
		return InteractionResult.SUCCESS;
	}

	private InteractionResult tryLoadFromInventory(Level level, Player player, InteractionHand hand, ItemStack injector) {
		InteractionHand other = hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
		ItemStack source = player.getItemInHand(other);
		int invSlot = -1;
		String detected = detectBrewKind(source);

		if (detected == null) {
			Inventory inv = player.getInventory();
			for (int i = 0; i < inv.getContainerSize(); i++) {
				ItemStack candidate = inv.getItem(i);
				String k = detectBrewKind(candidate);
				if (k != null) {
					source = candidate;
					invSlot = i;
					detected = k;
					break;
				}
			}
		}

		if (detected == null) {
			if (!level.isClientSide()) {
				player.sendOverlayMessage(Component.translatable("message.tomyen.apothecary_injector.no_brew")
						.withStyle(ChatFormatting.YELLOW));
			}
			return InteractionResult.FAIL;
		}

		if (level instanceof ServerLevel serverLevel) {
			Optional<PotionContents> potion = "potion".equals(detected)
					? Optional.ofNullable(source.get(DataComponents.POTION_CONTENTS))
					: Optional.empty();
			boolean returnsBottle = isBottled(source);

			InjectorLoad cur = getLoad(injector);
			boolean same = cur.charges() > 0 && cur.kind().equals(detected) && cur.potion().equals(potion);
			int nextCharges = same ? Math.min(MAX_CHARGES, cur.charges() + LOAD_PER_BOTTLE) : LOAD_PER_BOTTLE;
			InjectorLoad updated = new InjectorLoad(detected, nextCharges, potion);
			injector.set(TechWeaponsB.INJECTOR_LOAD, updated);

			if (!player.hasInfiniteMaterials()) {
				source.shrink(1);
				if (invSlot >= 0) {
					player.getInventory().setChanged();
				}
				if (returnsBottle) {
					ItemStack bottle = new ItemStack(Items.GLASS_BOTTLE);
					if (!player.getInventory().add(bottle)) {
						player.drop(bottle, false, Prediction.SERVER_ONLY);
					}
				}
			}

			serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
					SoundEvents.BOTTLE_EMPTY, SoundSource.PLAYERS, 0.9f, 1.2f);
			serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
					SoundEvents.PISTON_CONTRACT, SoundSource.PLAYERS, 0.45f, 1.6f);
			serverLevel.sendParticles(new DustParticleOptions(updated.colorRgb(), 1.1f),
					player.getX(), player.getY(0.65), player.getZ(), 12, 0.25, 0.25, 0.25, 0.03);
			player.sendOverlayMessage(Component.translatable("message.tomyen.apothecary_injector.loaded",
					updated.displayLabel(), nextCharges, MAX_CHARGES).withStyle(ChatFormatting.GREEN));
		}
		player.getCooldowns().addCooldown(injector, 12);
		return InteractionResult.SUCCESS;
	}

	private static String detectBrewKind(ItemStack stack) {
		if (stack.isEmpty()) {
			return null;
		}
		if (stack.is(Herbalism.ANTI_RADIATION_TEA)) return "anti_radiation_tea";
		if (stack.is(Herbalism.CALMING_TEA)) return "calming_tea";
		if (stack.is(Herbalism.VIGOR_TONIC)) return "vigor_tonic";
		if (stack.is(Herbalism.MOONPETAL_TEA)) return "moonpetal_tea";
		if (stack.is(BogHags.HEXBREAKER_TEA)) return "hexbreaker_tea";
		if (stack.is(Herbalism.YARROW_POULTICE)) return "yarrow_poultice";
		if (stack.is(Herbalism.WOLFSBANE_PASTE)) return "wolfsbane_paste";
		if (stack.is(Items.POTION) || stack.is(Items.SPLASH_POTION) || stack.is(Items.LINGERING_POTION)) {
			PotionContents contents = stack.get(DataComponents.POTION_CONTENTS);
			if (contents != null && contents.hasEffects()) {
				return "potion";
			}
		}
		return null;
	}

	private static boolean isBottled(ItemStack stack) {
		return stack.is(Herbalism.ANTI_RADIATION_TEA) || stack.is(Herbalism.CALMING_TEA)
				|| stack.is(Herbalism.VIGOR_TONIC) || stack.is(Herbalism.MOONPETAL_TEA)
				|| stack.is(BogHags.HEXBREAKER_TEA) || stack.is(Items.POTION);
	}

	@Override
	public boolean isBarVisible(ItemStack stack) {
		return getLoad(stack).charges() > 0;
	}

	@Override
	public int getBarWidth(ItemStack stack) {
		return Math.round(13.0f * getLoad(stack).charges() / (float) MAX_CHARGES);
	}

	@Override
	public int getBarColor(ItemStack stack) {
		return getLoad(stack).colorRgb();
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
			Consumer<Component> tooltip, TooltipFlag flag) {
		InjectorLoad load = getLoad(stack);
		if (load.charges() > 0) {
			SkyblockTooltip.status(tooltip, "Chamber", load.displayLabel() + " (" + load.charges() + "/" + MAX_CHARGES + ")", ChatFormatting.GREEN);
		} else {
			SkyblockTooltip.status(tooltip, "Chamber", "Standard Herbal Darts", ChatFormatting.DARK_GREEN);
		}
		tooltip.accept(Component.empty());
		SkyblockTooltip.ability(tooltip, "Bio-Dart", "RIGHT CLICK");
		SkyblockTooltip.line(tooltip, "Fire a pressurized dart that ", SkyblockTooltip.hl("heals & buffs", ChatFormatting.GREEN),
				" allies or poisons & weakens foes.");
		SkyblockTooltip.cooldown(tooltip, "0.5s");
		tooltip.accept(Component.empty());
		SkyblockTooltip.ability(tooltip, "Load Chamber", "SHIFT + RIGHT CLICK");
		SkyblockTooltip.line(tooltip, "Load Kettle tea, poultice, or Potion from inventory (",
				SkyblockTooltip.hl(LOAD_PER_BOTTLE + " darts", ChatFormatting.AQUA), "/bottle).");
	}
}
