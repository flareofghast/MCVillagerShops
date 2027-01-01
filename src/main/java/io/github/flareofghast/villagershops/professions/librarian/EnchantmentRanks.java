package io.github.flareofghast.villagershops.professions.librarian;

import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.item.enchantment.Enchantment;

import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;

public final class EnchantmentRanks {
	private EnchantmentRanks() {}

	public static boolean isModded(Identifier id) {
		return !Identifier.DEFAULT_NAMESPACE.equals(id.getNamespace());
	}

	public static Map<Integer, Integer> defaultLevels(Identifier id, Holder<Enchantment> holder) {
		var enchantment = holder.value();
		boolean doubled = holder.is(EnchantmentTags.DOUBLE_TRADE_PRICE);
		Map<Integer, Integer> levels = new TreeMap<>();
		int max = enchantment.getMaxLevel();
		for (int level = enchantment.getMinLevel(); level <= max; level++) {
			levels.put(level, isModded(id) ? 1 : priceRank(level, doubled));
		}
		return Collections.unmodifiableMap(levels);
	}

	// Average every vanilla base roll after doubling and capping, before player discounts.
	static int priceRank(int level, boolean doubled) {
		int rolls = 5 + 10 * level;
		int sum = 0;
		for (int roll = 0; roll < rolls; roll++) {
			sum += Math.min(64, (2 + 3 * level + roll) * (doubled ? 2 : 1));
		}
		// Ordinary books average about 12, 20, 28, 36 and 44 emeralds.
		int average = sum / rolls;
		if (average < 16) return 1;
		if (average < 24) return 2;
		if (average < 32) return 3;
		if (average < 40) return 4;
		return 5;
	}

	// Vanilla book rewards through Expert. Master follows the librarian's candle trades.
	static int bookXp(int rank) {
		return switch (rank) {
			case 1 -> 1;
			case 2 -> 5;
			case 3 -> 10;
			case 4 -> 15;
			case 5 -> 30;
			default -> throw new IllegalArgumentException("Invalid book rank " + rank);
		};
	}
}
