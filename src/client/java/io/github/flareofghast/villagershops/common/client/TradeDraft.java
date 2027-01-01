package io.github.flareofghast.villagershops.common.client;

import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;

/** Unsaved trade pool edits for one scope. Each repeatable copy has its own rank. */
final class TradeDraft {
	private final TreeMap<String, Integer> overrides = new TreeMap<>();

	void read(JsonObject config) {
		overrides.clear();
		if (config.has("tradeRanks")) {
			config.getAsJsonObject("tradeRanks").entrySet().forEach(e -> overrides.put(e.getKey(), e.getValue().getAsInt()));
		}
	}

	void copyFrom(TradeDraft source) {
		overrides.clear();
		overrides.putAll(source.overrides);
	}

	JsonObject toJson() {
		var result = new JsonObject();
		overrides.forEach(result::addProperty);
		return result;
	}

	private int rankOf(CatalogueEntry entry) {
		return overrides.getOrDefault(entry.id(), entry.defaultRank());
	}

	List<CatalogueEntry> atRank(List<CatalogueEntry> entries, int rank) {
		var result = new ArrayList<CatalogueEntry>();
		for (var entry : entries) {
			if (rankOf(entry) == rank) result.add(entry);
			if (!entry.repeatable()) continue;
			String prefix = entry.id() + "#";
			for (var copy : overrides.tailMap(prefix).entrySet()) {
				if (!copy.getKey().startsWith(prefix)) break;
				if (copy.getValue() == rank) result.add(entry.copyWithId(copy.getKey()));
			}
		}
		return result;
	}

	void addCopy(CatalogueEntry entry, int rank) {
		if (rankOf(entry) == 0) {
			assign(entry, rank);
			return;
		}
		int copy = 1;
		while (overrides.containsKey(entry.id() + "#" + copy)) copy++;
		overrides.put(entry.id() + "#" + copy, rank);
	}

	void assign(CatalogueEntry entry, int rank) {
		boolean copy = entry.id().contains("#");
		// X disables an original repeatable trade and deletes a copy. Other trades reset.
		boolean reset = copy ? rank == 0 : rank == entry.defaultRank() || (rank == 0 && !entry.repeatable());
		if (reset) overrides.remove(entry.id());
		else overrides.put(entry.id(), rank);
	}
}
