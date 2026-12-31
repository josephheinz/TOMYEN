package com.jheinz.tomyen.herbalism;

import java.util.Locale;
import java.util.function.Consumer;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.netty.buffer.ByteBuf;

import org.jspecify.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipProvider;
import net.minecraft.world.level.block.state.BlockState;

import com.jheinz.tomyen.GunItem;
import com.jheinz.tomyen.MagazineItem;
import com.jheinz.tomyen.ModComponents;
import com.jheinz.tomyen.ModEffects;
import com.jheinz.tomyen.datacenter.DataCenters;
import com.jheinz.tomyen.drill.DrillItem;
import com.jheinz.tomyen.holy.HolyLight;
import com.jheinz.tomyen.silver.EvilBane;
import com.jheinz.tomyen.skullcrane.Skullcrane;
import com.jheinz.tomyen.vampire.Vampire;
import com.jheinz.tomyen.werewolf.Werewolf;

/**
 * Herbalism coatings applied to Guns, Magazines, and Mining Drills:
 * <ul>
 *   <li><b>Wolfsbane</b> (Guns/Mags): +50% damage + Weakness &amp; Wither vs Werewolves &amp; beasts, piercing Werewolf hide.</li>
 *   <li><b>Garlic</b> (Guns/Mags): +50% (+75% vs Vampires) holy/fire damage + 4s burn vs Vampires &amp; undead.</li>
 *   <li><b>Radroot</b> (Drills &amp; Guns): Mining radioactive ore prevents &amp; cleanses radiation; shots cleanse shooter radiation and deal bonus damage to irradiated foes.</li>
 *   <li><b>Moonpetal</b> (Guns/Mags &amp; Drills): Glowing mark + night/cave crit damage on guns; +40% faster mining at night or in dark caves on drills.</li>
 * </ul>
 */
public record HerbalCoating(Kind kind, int uses) {
	public enum Kind implements StringRepresentable {
		WOLFSBANE("wolfsbane", ChatFormatting.DARK_PURPLE, 0x9B59D0, 32, 64, true, false),
		GARLIC("garlic", ChatFormatting.YELLOW, 0xF2E5A0, 32, 64, true, false),
		RADROOT("radroot", ChatFormatting.GREEN, 0x7CC948, 32, 64, true, true),
		MOONPETAL("moonpetal", ChatFormatting.AQUA, 0x6EEBFF, 32, 64, true, true);

		public static final Codec<Kind> CODEC = StringRepresentable.fromEnum(Kind::values);
		public static final StreamCodec<ByteBuf, Kind> STREAM_CODEC =
				ByteBufCodecs.VAR_INT.map(i -> values()[Math.floorMod(i, values().length)], Kind::ordinal);

		private final String id;
		private final ChatFormatting chatColor;
		private final int rgb;
		private final int perCraft;
		private final int maxUses;
		private final boolean fitsFirearm;
		private final boolean fitsDrill;

		Kind(String id, ChatFormatting chatColor, int rgb, int perCraft, int maxUses, boolean fitsFirearm, boolean fitsDrill) {
			this.id = id;
			this.chatColor = chatColor;
			this.rgb = rgb;
			this.perCraft = perCraft;
			this.maxUses = maxUses;
			this.fitsFirearm = fitsFirearm;
			this.fitsDrill = fitsDrill;
		}

		@Override
		public String getSerializedName() {
			return id;
		}

		public ChatFormatting chatColor() {
			return chatColor;
		}

		public int rgb() {
			return rgb;
		}

		public int perCraft() {
			return perCraft;
		}

		public int maxUses() {
			return maxUses;
		}

		public boolean fitsFirearm() {
			return fitsFirearm;
		}

		public boolean fitsDrill() {
			return fitsDrill;
		}

		public Component displayName() {
			return Component.translatable("herbal_coating.tomyen." + id);
		}
	}

	public static final Codec<HerbalCoating> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Kind.CODEC.fieldOf("kind").forGetter(HerbalCoating::kind),
			Codec.INT.fieldOf("uses").forGetter(HerbalCoating::uses)
	).apply(instance, HerbalCoating::new));

	public static final StreamCodec<RegistryFriendlyByteBuf, HerbalCoating> STREAM_CODEC = StreamCodec.composite(
			Kind.STREAM_CODEC, HerbalCoating::kind,
			ByteBufCodecs.VAR_INT, HerbalCoating::uses,
			HerbalCoating::new);

	public static final float MOONPETAL_DRILL_SPEED = 1.4f;
	private static final int RADROOT_MINING_CLEANSE_TICKS = 600;
	private static final int RADROOT_MINING_SHIELD_TICKS = 200;
	private static final int RADROOT_SHOT_CLEANSE_TICKS = 200;
	private static final int RADROOT_SHOT_SHIELD_TICKS = 160;

	public static @Nullable HerbalCoating of(ItemStack stack) {
		if (stack.isEmpty()) {
			return null;
		}
		HerbalCoating c = stack.get(ModComponents.HERBAL_COATING);
		return c != null && c.uses() > 0 ? c : null;
	}

	public static boolean isDrill(ItemStack stack) {
		return stack.getItem() instanceof DrillItem || stack.is(DataCenters.AUTO_SMELT_DRILL);
	}

	public static boolean isFirearmOrMag(ItemStack stack) {
		return stack.getItem() instanceof GunItem || stack.getItem() instanceof MagazineItem;
	}

	public static boolean canCoat(ItemStack target, Kind kind) {
		if (target.isEmpty()) {
			return false;
		}
		if (isFirearmOrMag(target)) {
			return kind.fitsFirearm();
		}
		if (isDrill(target)) {
			return kind.fitsDrill();
		}
		return false;
	}

	/** Which herbal coating this crafting ingredient provides, or null if it isn't a coating herb/extract. */
	public static @Nullable Kind ingredientKind(ItemStack stack) {
		if (stack.isEmpty()) {
			return null;
		}
		if (stack.is(Herbalism.WOLFSBANE_PASTE) || stack.is(Herbalism.WOLFSBANE.asItem())) {
			return Kind.WOLFSBANE;
		}
		if (stack.is(Herbalism.GARLIC) || stack.is(Herbalism.ROASTED_GARLIC)) {
			return Kind.GARLIC;
		}
		if (stack.is(Herbalism.RADROOT.asItem()) || stack.is(Herbalism.ANTI_RADIATION_TEA)) {
			return Kind.RADROOT;
		}
		if (stack.is(Herbalism.MOONPETAL.asItem()) || stack.is(Herbalism.MOONPETAL_TEA) || stack.is(Herbalism.MOONPETAL_BAIT)) {
			return Kind.MOONPETAL;
		}
		return null;
	}

	/** Applies or tops up a coating onto a copy of {@code stack}. */
	public static ItemStack apply(ItemStack stack, Kind kind) {
		HerbalCoating existing = of(stack);
		int nextUses = existing != null && existing.kind() == kind
				? Math.min(kind.maxUses(), existing.uses() + kind.perCraft())
				: kind.perCraft();
		stack.set(ModComponents.HERBAL_COATING, new HerbalCoating(kind, nextUses));
		return stack;
	}

	/** Transfers coating from a loaded Magazine / Speedloader onto a Gun during reload. */
	public static void transferToGun(ItemStack magazine, ItemStack gun) {
		HerbalCoating magCoating = of(magazine);
		if (magCoating == null || !magCoating.kind().fitsFirearm()) {
			return;
		}
		HerbalCoating existing = of(gun);
		int combined = existing != null && existing.kind() == magCoating.kind()
				? Math.min(magCoating.kind().maxUses(), existing.uses() + magCoating.uses())
				: magCoating.uses();
		gun.set(ModComponents.HERBAL_COATING, new HerbalCoating(magCoating.kind(), combined));
	}

	/** Consumes one charge of coating from {@code stack} (removing the component at 0). */
	public static void consumeUse(ItemStack stack, @Nullable Player user) {
		if (user != null && user.hasInfiniteMaterials()) {
			return;
		}
		HerbalCoating coating = of(stack);
		if (coating == null) {
			return;
		}
		if (coating.uses() > 1) {
			stack.set(ModComponents.HERBAL_COATING, new HerbalCoating(coating.kind(), coating.uses() - 1));
		} else {
			stack.remove(ModComponents.HERBAL_COATING);
		}
	}

	// --- Firearm Combat Hooks ------------------------------------------------------------------------------------

	public static boolean isBeast(Entity target) {
		return target instanceof Werewolf
				|| target instanceof Animal
				|| target instanceof Skullcrane
				|| target.getType().getCategory() == MobCategory.CREATURE;
	}

	public static boolean isUndeadOrVampire(Entity target) {
		return target instanceof Vampire
				|| target.is(EntityTypeTags.UNDEAD)
				|| HolyLight.isEvil(target);
	}

	/**
	 * Damage multiplier for a coated gun shot hitting {@code target}. Also notifies {@link EvilBane.Wary}
	 * werewolves when hit by Wolfsbane so coated bullets pierce their hide resistance.
	 */
	public static float gunDamageMultiplier(ServerLevel level, ItemStack gun, Entity target) {
		HerbalCoating coating = of(gun);
		if (coating == null) {
			return 1.0f;
		}
		return switch (coating.kind()) {
			case WOLFSBANE -> {
				if (isBeast(target)) {
					if (target instanceof EvilBane.Wary wary) {
						wary.struckBySilver();
					}
					yield 1.5f;
				}
				yield 1.0f;
			}
			case GARLIC -> {
				if (target instanceof Vampire) {
					yield 1.75f;
				}
				yield isUndeadOrVampire(target) ? 1.5f : 1.0f;
			}
			case RADROOT -> {
				if (target instanceof LivingEntity living && living.hasEffect(ModEffects.RADIATION_SICKNESS)) {
					yield 1.25f;
				}
				yield 1.0f;
			}
			case MOONPETAL -> {
				boolean dark = level.isDarkOutside() || level.getMaxLocalRawBrightness(target.blockPosition()) <= 7;
				yield dark ? 1.35f : 1.15f;
			}
		};
	}

	/**
	 * Applies post-hit coating status effects and particles on {@code target} (and shooter cleanse for Radroot).
	 * Returns true if the coating actually triggered on this hit (so callers consume 1 charge per shot).
	 */
	public static boolean afterGunHit(ServerLevel level, Player shooter, ItemStack gun, Entity target) {
		HerbalCoating coating = of(gun);
		if (coating == null) {
			return false;
		}
		double x = target.getX(), y = target.getY(0.55), z = target.getZ();
		switch (coating.kind()) {
			case WOLFSBANE -> {
				if (!isBeast(target)) {
					return false;
				}
				if (target instanceof LivingEntity living) {
					living.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 0), shooter);
					living.addEffect(new MobEffectInstance(MobEffects.WITHER, 60, 0), shooter);
				}
				level.sendParticles(new DustParticleOptions(coating.kind().rgb(), 1.1f), x, y, z, 12,
						target.getBbWidth() * 0.4, target.getBbHeight() * 0.3, target.getBbWidth() * 0.4, 0.02);
				return true;
			}
			case GARLIC -> {
				if (!isUndeadOrVampire(target)) {
					return false;
				}
				if (target instanceof Vampire vampire) {
					vampire.reveal();
				}
				target.igniteForSeconds(4.0f);
				level.sendParticles(new DustParticleOptions(coating.kind().rgb(), 1.0f), x, y, z, 10,
						target.getBbWidth() * 0.4, target.getBbHeight() * 0.3, target.getBbWidth() * 0.4, 0.02);
				level.sendParticles(ParticleTypes.END_ROD, x, y, z, 6, 0.2, 0.35, 0.2, 0.05);
				return true;
			}
			case RADROOT -> {
				HerbalRemedies.easeRadiation(shooter, RADROOT_SHOT_CLEANSE_TICKS);
				shooter.addEffect(new MobEffectInstance(Herbalism.RADIOPROTECTION, RADROOT_SHOT_SHIELD_TICKS, 0, true, false, true));
				level.sendParticles(new DustParticleOptions(coating.kind().rgb(), 1.0f), x, y, z, 8,
						0.25, 0.3, 0.25, 0.02);
				return true;
			}
			case MOONPETAL -> {
				if (target instanceof LivingEntity living) {
					living.addEffect(new MobEffectInstance(MobEffects.GLOWING, 160, 0), shooter);
				}
				level.sendParticles(new DustParticleOptions(coating.kind().rgb(), 1.0f), x, y, z, 10,
						target.getBbWidth() * 0.4, target.getBbHeight() * 0.3, target.getBbWidth() * 0.4, 0.02);
				level.sendParticles(ParticleTypes.GLOW, x, y, z, 6, 0.25, 0.35, 0.25, 0.02);
				return true;
			}
		}
		return false;
	}

	// --- Mining Drill Hooks --------------------------------------------------------------------------------------

	/**
	 * Called when a player mines a Uranium / radioactive ore block.
	 * If holding a Radroot-coated drill, prevents radiation buildup, cleanses existing sickness, and consumes 1 use.
	 */
	public static boolean handleRadioactiveMining(ServerPlayer player) {
		ItemStack held = player.getMainHandItem();
		HerbalCoating coating = of(held);
		if (coating == null || coating.kind() != Kind.RADROOT || !isDrill(held)) {
			return false;
		}
		HerbalRemedies.easeRadiation(player, RADROOT_MINING_CLEANSE_TICKS);
		player.addEffect(new MobEffectInstance(Herbalism.RADIOPROTECTION, RADROOT_MINING_SHIELD_TICKS, 0, true, false, true));
		consumeUse(held, player);
		if (player.level() instanceof ServerLevel sl) {
			sl.sendParticles(new DustParticleOptions(Kind.RADROOT.rgb(), 1.0f),
					player.getX(), player.getY(0.5), player.getZ(), 10, 0.35, 0.4, 0.35, 0.02);
		}
		return true;
	}

	/** Moonpetal-coated drills dig 40% faster at night or in dark caves! */
	public static float destroySpeed(Player player, BlockState state, float speed) {
		ItemStack held = player.getMainHandItem();
		HerbalCoating coating = of(held);
		if (coating != null && coating.kind() == Kind.MOONPETAL && isDrill(held) && held.getDestroySpeed(state) > 1.0f) {
			boolean dark = player.level().isDarkOutside() || player.level().getMaxLocalRawBrightness(player.blockPosition()) <= 7;
			if (dark) {
				return speed * MOONPETAL_DRILL_SPEED;
			}
		}
		return speed;
	}

	/** Consumes a Moonpetal charge when a Moonpetal-coated drill digs in the dark. */
	public static void onDrillMineBlock(ItemStack drill, ServerLevel level, LivingEntity owner) {
		HerbalCoating coating = of(drill);
		if (coating == null || coating.kind() != Kind.MOONPETAL || !isDrill(drill)) {
			return;
		}
		boolean dark = level.isDarkOutside() || level.getMaxLocalRawBrightness(owner.blockPosition()) <= 7;
		if (dark) {
			consumeUse(drill, owner instanceof Player p ? p : null);
			if (level.getRandom().nextInt(3) == 0) {
				level.sendParticles(new DustParticleOptions(Kind.MOONPETAL.rgb(), 0.9f),
						owner.getX(), owner.getY(0.6), owner.getZ(), 4, 0.3, 0.3, 0.3, 0.02);
			}
		}
	}

	// --- Tooltip -------------------------------------------------------------------------------------------------

	public static TooltipProvider tooltip(HerbalCoating coating) {
		return (Item.TooltipContext context, Consumer<Component> tooltip, TooltipFlag flag, DataComponentGetter components) ->
				tooltip.accept(Component.translatable("tooltip.tomyen.herbal_coating",
						coating.kind().displayName(), coating.uses())
						.withStyle(coating.kind().chatColor()));
	}
}
