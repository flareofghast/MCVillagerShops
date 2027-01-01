package io.github.flareofghast.villagershops.professions.librarian;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShelfCatalogueTest {
	@Test
	void personalOffersPrecedeTheSameShelfSequenceAtEveryRank() {
		var shelves = new LinkedHashSet<>(List.of("curated", "novice", "expert"));
		var offers = new LinkedHashMap<String, String>();
		offers.put("expert", "locked expert");
		offers.put("novice", "novice");
		offers.put("first", "personal one");
		offers.put("curated", "curated");
		offers.put("second", "personal two");
		assertEquals(List.of("personal one", "personal two", "curated", "novice", "locked expert"),
				ShelfCatalogue.orderedOffers(offers, shelves));
		offers.put("expert", "expert");
		assertEquals(List.of("personal one", "personal two", "curated", "novice", "expert"),
				ShelfCatalogue.orderedOffers(offers, shelves));
	}

	@Test
	void newShelfInheritsLibraryLockEvenWhenUntradedReaderOpensFirst() {
		var added = new ShelfCatalogue.Shelf(10L, null);
		var original = new ShelfCatalogue.Shelf(20L, 42L);
		for (var shelves : List.of(List.of(added, original), List.of(original, added))) {
			var first = ShelfCatalogue.resolve(shelves, 91L, false);
			assertEquals(42L, first.seedToLock());
			assertEquals(first, ShelfCatalogue.resolve(shelves, 42L, true));
			assertEquals(10L ^ 42L, first.seeds().get(shelves.indexOf(added)));
		}
	}

	@Test
	void unclaimedShelvesRemainProvisionalAndExistingLocksAreNeverReplaced() {
		var fresh = List.of(new ShelfCatalogue.Shelf(10L, null));
		assertNull(ShelfCatalogue.resolve(fresh, 91L, false).seedToLock());
		assertEquals(91L, ShelfCatalogue.resolve(fresh, 91L, true).seedToLock());
		var mixed = List.of(new ShelfCatalogue.Shelf(10L, 42L), new ShelfCatalogue.Shelf(20L, 55L));
		assertEquals(List.of(10L ^ 42L, 20L ^ 55L), ShelfCatalogue.resolve(mixed, 91L, true).seeds());
	}

	@Test
	void shelfTitlesAndCapacityRepeatForEveryReader() {
		var books = List.of("a", "b", "c", "d", "e", "f");
		var shelves = List.of(100L, 101L);
		var first = ShelfCatalogue.draw(shelves, books, 1, 2, book -> false);
		assertEquals(first, ShelfCatalogue.draw(shelves, books, 1, 2, book -> false));
		var single = ShelfCatalogue.draw(List.of(100L), books, 1, 2, book -> false);
		assertEquals(single, first.subList(0, single.size()));
		assertEquals(first.size(), Set.copyOf(first).size());
	}

	@Test
	void addingCuratedBooksDoesNotRerollUnrelatedTitles() {
		var books = List.of("a", "b", "c", "d", "e", "f");
		var shelves = List.of(9L, 11L);
		var original = ShelfCatalogue.draw(shelves, books, 1, 1, book -> false);
		for (var curated : books) {
			var next = ShelfCatalogue.draw(shelves, books, 1, 1, curated::equals);
			assertEquals(2, next.size());
			for (var title : original) {
				if (!title.equals(curated)) assertTrue(next.contains(title));
			}
		}
		assertEquals(List.of(), ShelfCatalogue.draw(shelves, books, 1, 1, book -> true));
	}

	@Test
	void duplicateDrawsFillDistinctSlotsAndStopAtThePoolLimit() {
		var books = List.of("a", "b", "c");
		assertEquals(List.of(), ShelfCatalogue.draw(List.of(), books, 1, 2, book -> false));
		assertEquals(List.of(), ShelfCatalogue.draw(List.of(1L), List.of(), 1, 2, book -> false));
		var full = ShelfCatalogue.draw(List.of(1L, 2L), books, 9999, 9999, book -> false);
		assertEquals(3, full.size());
		assertEquals(Set.copyOf(books), Set.copyOf(full));
	}
}
