package io.github.flareofghast.villagershops.professions.librarian;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.function.Function;
import java.util.function.ToIntFunction;

/** Select in the librarian's remembered order, reserving exact ranks before legacy slots. */
final class EarnedSlots {
	private EarnedSlots() {}

	// Shuffle only the earned draw. Keep the original order for shelf selection.
	static <T> List<T> noviceDraw(List<T> pool, Random random) {
		var draw = new ArrayList<>(pool);
		Collections.shuffle(draw, random);
		return draw;
	}

	static <T, K> Set<K> select(List<Integer> ranks, List<T> candidates,
			ToIntFunction<T> requiredRank, Function<T, K> key) {
		var known = new HashSet<K>();
		int[] slots = new int[6];
		for (int earned : ranks) slots[earned]++;
		for (T candidate : candidates) {
			int tier = requiredRank.applyAsInt(candidate);
			if (slots[tier] > 0 && known.add(key.apply(candidate))) slots[tier]--;
		}
		for (T candidate : candidates) {
			if (slots[0] == 0) break;
			if (known.add(key.apply(candidate))) slots[0]--;
		}
		return known;
	}
}
