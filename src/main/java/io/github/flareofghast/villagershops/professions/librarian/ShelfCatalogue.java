package io.github.flareofghast.villagershops.professions.librarian;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.TreeSet;
import java.util.function.Predicate;

final class ShelfCatalogue {
	private ShelfCatalogue() {}

	// Key previews by the original title so unlocking a book never moves its row.
	static <K, V> List<V> orderedOffers(Map<K, V> offers, Set<K> shelfOrder) {
		var rows = new ArrayList<V>(offers.size());
		offers.forEach((key, offer) -> {
			if (!shelfOrder.contains(key)) rows.add(offer);
		});
		for (K key : shelfOrder) rows.add(offers.get(key));
		return rows;
	}

	record Shelf(long position, Long lockedSeed) {}
	record Rolls(List<Long> seeds, Long seedToLock) {}

	// Finish the scan before choosing a seed. A new shelf can precede every locked
	// shelf in scan order. Existing locks always retain their own seeds.
	static Rolls resolve(List<Shelf> shelves, long personalSeed, boolean traded) {
		Long shared = null;
		for (var shelf : shelves) {
			if (shelf.lockedSeed() != null) {
				shared = shelf.lockedSeed();
				break;
			}
		}
		if (shared == null && traded) shared = personalSeed;
		long fallback = shared == null ? personalSeed : shared;
		var result = new ArrayList<Long>(shelves.size());
		for (var shelf : shelves) {
			result.add(shelf.position() ^ (shelf.lockedSeed() == null ? fallback : shelf.lockedSeed()));
		}
		return new Rolls(result, shared);
	}

	// Scan order is absolute chunk, section and block order. Each shelf gets its own
	// draw so a neighbouring lectern does not change the random sequence.
	static <T> List<T> draw(List<Long> seeds, List<T> sortedBooks, int min, int max, Predicate<T> curated) {
		if (seeds.isEmpty() || sortedBooks.isEmpty()) return List.of();
		var available = new TreeSet<Integer>();
		// Removing curated books from the indexed list would reroll every unrelated shelf.
		for (int i = 0; i < sortedBooks.size(); i++) {
			if (!curated.test(sortedBooks.get(i))) available.add(i);
		}
		if (available.isEmpty()) return List.of();
		var books = new ArrayList<T>();
		for (long seed : seeds) {
			var random = new SplittableRandom(seed);
			int count = random.nextInt(min, max + 1);
			for (int i = 0; i < count; i++) {
				// Resolve duplicates without retrying indefinitely in a full library.
				Integer index = available.ceiling(random.nextInt(sortedBooks.size()));
				if (index == null) index = available.first();
				available.remove(index);
				books.add(sortedBooks.get(index));
				if (available.isEmpty()) return books;
			}
		}
		return books;
	}
}
