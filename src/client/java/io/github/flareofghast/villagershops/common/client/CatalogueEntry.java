package io.github.flareofghast.villagershops.common.client;

import com.google.gson.JsonObject;
import io.github.flareofghast.villagershops.common.TradePools;
import io.github.flareofghast.villagershops.professions.librarian.LibrarianRules;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;

record CatalogueEntry(String id, String name, int level, ItemStack icon, String exchange, int defaultRank) {
	CatalogueEntry(String id, String name, int level) {
		this(id, name, level, ItemStack.EMPTY, "", 0);
	}

	boolean repeatable() {
		return level == 0 && TradePools.repeatable(id);
	}

	CatalogueEntry copyWithId(String key) {
		return new CatalogueEntry(key, name, level, icon, exchange, defaultRank);
	}

	boolean standardRoll() {
		return level == 0 && LibrarianRules.standardBookRoll(TradePools.template(id));
	}

	static CatalogueEntry trade(String id, JsonObject items, EditorTab tab, int defaultRank) {
		String path = id.substring(id.lastIndexOf('/') + 1);
		if (items == null || !items.has("wants") || !items.has("gives")) {
			return new CatalogueEntry(id, path.replace('_', ' '), 0, tab.icon, "", defaultRank);
		}
		var input = tradeItem(items, "wants");
		var extra = tradeItem(items, "additional_wants");
		var output = tradeItem(items, "gives");
		boolean sell = output.is(Items.EMERALD);
		var icon = sell ? input : output;
		// The effect is rolled later. An empty tipped arrow has a misleading "Uncraftable" name.
		String name = icon.is(Items.TIPPED_ARROW) ? "Tipped Arrow" : icon.getHoverName().getString();
		if (!sell && path.startsWith("emerald_enchanted_")) {
			icon.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
			name = "Enchanted " + name;
		} else if (!sell && path.startsWith("emerald_dyed_")) {
			name = "Dyed " + name;
		}
		String payment = input.getHoverName().getString();
		if (!extra.isEmpty()) payment += " + " + extra.getHoverName().getString();
		if (TradePools.repeatable(id) && output.is(Items.ENCHANTED_BOOK)) {
			String label = "Buy Enchanted Book";
			if (!LibrarianRules.standardBookRoll(id)) label += " (" + path.replace('_', ' ') + ")";
			return new CatalogueEntry(id, label, 0, icon, payment + " → Enchanted Book", defaultRank);
		}
		return new CatalogueEntry(id, (sell ? "Sell " : "Buy ") + name, 0, icon,
				payment + " → " + (sell ? output.getHoverName().getString() : name), defaultRank);
	}

	private static ItemStack tradeItem(JsonObject items, String field) {
		if (!items.has(field)) return ItemStack.EMPTY;
		return BuiltInRegistries.ITEM.getOptional(Identifier.parse(items.get(field).getAsString()))
				.map(ItemStack::new).orElse(ItemStack.EMPTY);
	}
}
