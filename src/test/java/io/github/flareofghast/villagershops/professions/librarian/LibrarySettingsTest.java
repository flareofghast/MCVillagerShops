package io.github.flareofghast.villagershops.professions.librarian;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class LibrarySettingsTest {
	private static LibrarySettings parse(String fields) {
		return LibrarySettings.read(JsonParser.parseString("{\"library\":{" + fields + "}}").getAsJsonObject());
	}

	@Test
	void legacyBaseTradesDoesNotGrantExtraSlots() {
		assertEquals(LibrarySettings.DEFAULT, parse("\"baseTrades\":9"));
	}

	@Test
	void equalShelfBoundsAreAllowedAboveTwo() {
		var settings = parse("\"minPerShelf\":60,\"maxPerShelf\":60");
		assertEquals(60, settings.minPerShelf());
		assertEquals(60, settings.maxPerShelf());
	}

	@ParameterizedTest
	@ValueSource(strings = {
			"\"minPerShelf\":60,\"maxPerShelf\":2", "\"minDiscount\":5,\"maxDiscount\":4",
			"\"radius\":65", "\"radius\":-1", "\"radius\":1.5", "\"radius\":\"20\"",
			"\"minimumCost\":0", "\"minimumCost\":65", "\"duplicateLimit\":10000",
			"\"minPerShelf\":0", "\"maxPerShelf\":2147483648", "\"unrecognised\":1"
	})
	void rejectsInvalidSettings(String fields) {
		assertThrows(IllegalArgumentException.class, () -> parse(fields));
	}
}
