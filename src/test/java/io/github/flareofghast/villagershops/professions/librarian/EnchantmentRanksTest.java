package io.github.flareofghast.villagershops.professions.librarian;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class EnchantmentRanksTest {
	@ParameterizedTest
	@CsvSource({"1,1", "2,5", "3,10", "4,15", "5,30"})
	void ordinaryPricesAndVillagerRewards(int rank, int xp) {
		assertEquals(rank, EnchantmentRanks.priceRank(rank, false));
		assertEquals(xp, EnchantmentRanks.bookXp(rank));
	}

	@Test
	void doubledLevelOneBookUsesJourneymanPricing() {
		assertEquals(3, EnchantmentRanks.priceRank(1, true));
	}

	@Test
	void unassignedRankCannotAwardXp() {
		assertThrows(IllegalArgumentException.class, () -> EnchantmentRanks.bookXp(0));
	}
}
