package io.github.flareofghast.villagershops.professions.librarian;

import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class EarnedSlotsTest {
	private record Book(String name, int rank) {}

	private static Set<String> select(List<Integer> ranks, Book... books) {
		return EarnedSlots.select(ranks, List.of(books), Book::rank, Book::name);
	}

	@Test
	void promotionCannotFillAnEmptyTierWithLowerBooks() {
		assertEquals(Set.of("expert"), select(List.of(4, 5),
				new Book("novice", 1), new Book("expert", 4), new Book("another expert", 4)));
	}

	@Test
	void legacySlotsLeaveExactMatchesAvailable() {
		assertEquals(Set.of("master", "novice"), select(List.of(0, 5),
				new Book("master", 5), new Book("novice", 1), new Book("expert", 4)));
	}

	@Test
	void repeatedRollsUseDistinctBooksInRememberedOrder() {
		var first = new Book("first", 3);
		assertEquals(Set.of("first", "second"), select(List.of(3, 3),
				first, first, new Book("second", 3), new Book("third", 3)));
	}

	@Test
	void noviceRerollsCanLearnShelfTitlesWithoutChangingShelfOrder() {
		var pool = List.of(new Book("shelf", 1), new Book("a", 1), new Book("b", 1));
		var seen = new java.util.HashSet<String>();
		var random = new java.util.Random(42);
		for (int i = 0; i < 20; i++) {
			var draw = EarnedSlots.noviceDraw(pool, random);
			seen.addAll(EarnedSlots.select(List.of(1), draw, Book::rank, Book::name));
			assertEquals("shelf", pool.getFirst().name());
			assertEquals(Set.of("a", "b", "shelf"),
					EarnedSlots.select(List.of(1, 1, 1), draw, Book::rank, Book::name));
		}
		assertEquals(Set.of("a", "b", "shelf"), seen);
	}

	@Test
	void noRollsMeansNoGuaranteedBook() {
		assertEquals(Set.of(), select(List.of(), new Book("one", 1)));
	}
}
