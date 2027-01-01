package io.github.flareofghast.villagershops.professions.librarian;

import com.google.gson.JsonObject;
import io.github.flareofghast.villagershops.common.ShopConfig;

import java.util.Set;

public record LibrarySettings(int radius, int minPerShelf, int maxPerShelf,
		int minDiscount, int maxDiscount, int duplicateLimit, int minimumCost) {
	private static final Set<String> KEYS = Set.of("radius", "baseTrades", "minPerShelf", "maxPerShelf",
			"minDiscount", "maxDiscount", "duplicateLimit", "minimumCost");
	public static final LibrarySettings DEFAULT = new LibrarySettings(20, 1, 2, 1, 3, 5, 1);

	public LibrarySettings {
		range("radius", radius, 64);
		range("minPerShelf", minPerShelf, 9999);
		range("maxPerShelf", maxPerShelf, 9999);
		range("minDiscount", minDiscount, 64);
		range("maxDiscount", maxDiscount, 64);
		range("duplicateLimit", duplicateLimit, 9999);
		range("minimumCost", minimumCost, 64);
		if (minPerShelf > maxPerShelf)
			throw new IllegalArgumentException("library.minPerShelf (" + minPerShelf + ") exceeds maxPerShelf (" + maxPerShelf + ")");
		if (minDiscount > maxDiscount)
			throw new IllegalArgumentException("library.minDiscount (" + minDiscount + ") exceeds maxDiscount (" + maxDiscount + ")");
	}

	private static void range(String key, int value, int max) {
		if (value < 1 || value > max) throw new IllegalArgumentException("library." + key + " must be 1 to " + max);
	}

	public static LibrarySettings read(JsonObject config) {
		if (!config.has("library")) return DEFAULT;
		if (!config.get("library").isJsonObject()) throw new IllegalArgumentException("library must be an object");
		JsonObject values = config.getAsJsonObject("library");
		for (String key : values.keySet()) {
			if (!KEYS.contains(key)) throw new IllegalArgumentException("Unknown setting library." + key);
		}
		// Validate legacy files, but never grant an extra guaranteed trade.
		if (values.has("baseTrades")) range("baseTrades", value(values, "baseTrades", 1), 9999);
		return new LibrarySettings(value(values, "radius", DEFAULT.radius),
				value(values, "minPerShelf", DEFAULT.minPerShelf),
				value(values, "maxPerShelf", DEFAULT.maxPerShelf),
				value(values, "minDiscount", DEFAULT.minDiscount),
				value(values, "maxDiscount", DEFAULT.maxDiscount),
				value(values, "duplicateLimit", DEFAULT.duplicateLimit),
				value(values, "minimumCost", DEFAULT.minimumCost));
	}

	private static int value(JsonObject values, String key, int fallback) {
		return values.has(key) ? ShopConfig.integer(values.get(key), "library." + key) : fallback;
	}
}
